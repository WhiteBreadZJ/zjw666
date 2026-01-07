package cn.bugstack.middleware.dynamic.thread.pool.sdk.trigger.listener;

import cn.bugstack.middleware.dynamic.thread.pool.sdk.domain.IDynamicThreadPoolService;
import cn.bugstack.middleware.dynamic.thread.pool.sdk.domain.model.entity.ThreadPoolConfigEntity;
import cn.bugstack.middleware.dynamic.thread.pool.sdk.registry.IRegistry;
import com.alibaba.fastjson.JSON;
import com.alibaba.nacos.api.config.listener.AbstractListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * @author Fuzhengwei bugstack.cn @小傅哥
 * @description 动态线程池变更监听 (Nacos版)
 */
public class ThreadPoolConfigAdjustListener extends AbstractListener {

    private final Logger logger = LoggerFactory.getLogger(ThreadPoolConfigAdjustListener.class);

    private final IDynamicThreadPoolService dynamicThreadPoolService;

    private final IRegistry registry;

    public ThreadPoolConfigAdjustListener(IDynamicThreadPoolService dynamicThreadPoolService, IRegistry registry) {
        this.dynamicThreadPoolService = dynamicThreadPoolService;
        this.registry = registry;
    }

    /**
     * Nacos 推送配置变更时触发此方法
     * @param configInfo Nacos 配置内容（通常是 JSON 字符串）
     */
    @Override
    public void receiveConfigInfo(String configInfo) {
        logger.info("动态线程池，收到 Nacos 配置变更推送: {}", configInfo);

        try {
            // 1. Nacos 传过来的是 JSON 字符串，通常包含该应用下所有线程池的配置列表
            List<ThreadPoolConfigEntity> changedConfigs = JSON.parseArray(configInfo, ThreadPoolConfigEntity.class);

            if (changedConfigs == null || changedConfigs.isEmpty()) {
                return;
            }

            // 2. 遍历配置列表，逐个更新本地线程池
            for (ThreadPoolConfigEntity threadPoolConfigEntity : changedConfigs) {
                logger.info("动态线程池，调整线程池配置。线程池名称:{} 核心线程数:{} 最大线程数:{}",
                        threadPoolConfigEntity.getThreadPoolName(),
                        threadPoolConfigEntity.getCorePoolSize(),
                        threadPoolConfigEntity.getMaximumPoolSize());

                // 执行更新逻辑
                dynamicThreadPoolService.updateThreadPoolConfig(threadPoolConfigEntity);

                // -----------------------------------------------------------
                // 3. 上报最新数据 (保持原有逻辑)
                // 注意：如果 registry.report 也是写回当前的 Nacos DataId，请务必小心死循环！
                // 建议 registry 上报到监控中心(Redis/Prometheus) 或 Nacos 的另一个只读 DataId
                // -----------------------------------------------------------

                // 查询并上报当前特定线程池的配置
                ThreadPoolConfigEntity threadPoolConfigEntityCurrent = dynamicThreadPoolService.queryThreadPoolConfigByName(threadPoolConfigEntity.getThreadPoolName());
                registry.reportThreadPoolConfigParameter(threadPoolConfigEntityCurrent);

                logger.info("动态线程池，上报线程池配置：{}", JSON.toJSONString(threadPoolConfigEntity));
            }

            // 4. 更新后上报所有线程池的最新列表数据
            List<ThreadPoolConfigEntity> threadPoolConfigEntities = dynamicThreadPoolService.queryThreadPoolList();
            registry.reportThreadPool(threadPoolConfigEntities);

        } catch (Exception e) {
            logger.error("动态线程池配置解析或更新异常, configInfo: {}", configInfo, e);
        }
    }
}