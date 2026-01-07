package cn.bugstack.middleware.dynamic.thread.pool.sdk.registry.nacos;

import cn.bugstack.middleware.dynamic.thread.pool.sdk.config.DynamicThreadPoolAutoProperties;
import cn.bugstack.middleware.dynamic.thread.pool.sdk.domain.model.entity.ThreadPoolConfigEntity;
import cn.bugstack.middleware.dynamic.thread.pool.sdk.domain.model.valobj.RegistryEnumVO;
import cn.bugstack.middleware.dynamic.thread.pool.sdk.registry.IRegistry;
import com.alibaba.fastjson.JSON;
import com.alibaba.nacos.api.NacosFactory;
import com.alibaba.nacos.api.config.ConfigService;
import com.alibaba.nacos.api.config.ConfigType;
import com.alibaba.nacos.api.exception.NacosException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;

import java.util.List;
import java.util.Properties;

public class NacosRegistry implements IRegistry {

    private final Logger log = LoggerFactory.getLogger(NacosRegistry.class);

    private final ConfigService configService;

    private final DynamicThreadPoolAutoProperties properties;

    public NacosRegistry(ConfigService configService, DynamicThreadPoolAutoProperties properties) {
        this.configService = configService;
        this.properties = properties;
    }

    @Override
    public void reportThreadPool(List<ThreadPoolConfigEntity> threadPoolEntities) {
        try {
            // 1. 获取 DataId
            String dataId = RegistryEnumVO.THREAD_POOL_CONFIG_LIST_KEY.getKey();

            // 2. 将对象转换为 JSON 字符串
            String content = JSON.toJSONString(threadPoolEntities);

            // 3. 发布配置到 Nacos
            // publishConfig(dataId, group, content, type)
            boolean success = configService.publishConfig(dataId, properties.getGroup(), content, ConfigType.JSON.getType());

            if (!success) {
                log.warn("Nacos 上报线程池列表失败, dataId: {}", dataId);
            }
        } catch (NacosException e) {
            log.error("Nacos 上报线程池列表异常", e);
        }
    }

    @Override
    public void reportThreadPoolConfigParameter(ThreadPoolConfigEntity threadPoolConfigEntity) {
        try {
            // 1. 构建 DataId
            String dataId = RegistryEnumVO.THREAD_POOL_CONFIG_PARAMETER_LIST_KEY.getKey()
                    + "_" + threadPoolConfigEntity.getAppName()
                    + "_" + threadPoolConfigEntity.getThreadPoolName();
            // 2. 转换内容
            String content = JSON.toJSONString(threadPoolConfigEntity);

            // 3. 发布配置
            boolean success = configService.publishConfig(dataId, properties.getGroup(), content, ConfigType.JSON.getType());

            if (!success) {
                log.warn("Nacos 上报单个线程池配置失败, dataId: {}", dataId);
            }
        } catch (NacosException e) {
            log.error("Nacos 上报单个线程池配置异常", e);
        }
    }
}
