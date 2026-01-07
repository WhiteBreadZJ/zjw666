package cn.bugstack.middleware.dynamic.thread.pool.sdk.config;

import cn.bugstack.middleware.dynamic.thread.pool.sdk.domain.DynamicThreadPoolService;
import cn.bugstack.middleware.dynamic.thread.pool.sdk.domain.IDynamicThreadPoolService;
import cn.bugstack.middleware.dynamic.thread.pool.sdk.domain.model.entity.ThreadPoolConfigEntity;
import cn.bugstack.middleware.dynamic.thread.pool.sdk.domain.model.valobj.RegistryEnumVO;
import cn.bugstack.middleware.dynamic.thread.pool.sdk.registry.IRegistry;
import cn.bugstack.middleware.dynamic.thread.pool.sdk.registry.nacos.NacosRegistry;
import cn.bugstack.middleware.dynamic.thread.pool.sdk.trigger.job.ThreadPoolDataReportJob;
import cn.bugstack.middleware.dynamic.thread.pool.sdk.trigger.listener.ThreadPoolConfigAdjustListener;
import com.alibaba.fastjson.JSON;
import com.alibaba.nacos.api.NacosFactory;
import com.alibaba.nacos.api.config.ConfigService;
import com.alibaba.nacos.api.exception.NacosException;
import org.apache.commons.lang.StringUtils;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.ThreadPoolExecutor;

import static cn.bugstack.middleware.dynamic.thread.pool.sdk.domain.model.valobj.RegistryEnumVO.THREAD_POOL_CONFIG_LIST_KEY;

@Configuration
@EnableConfigurationProperties(DynamicThreadPoolAutoProperties.class)
@EnableScheduling
public class DynamicThreadPoolAutoConfig {

    private final Logger logger = LoggerFactory.getLogger(DynamicThreadPoolAutoConfig.class);
    private String applicationName;


    @Bean("dynamicThreadConfigService")
    public ConfigService configService(DynamicThreadPoolAutoProperties properties) {
        // 如果配置没开启，直接返回 null 或者抛异常，视业务需求而定
        if (!properties.isEnable()) {
            return null;
        }

        Properties nacosProps = new Properties();
        // 必填：Nacos 地址
        nacosProps.put("serverAddr", properties.getServerAddr());

        // 选填：命名空间
        if (properties.getNamespace() != null) {
            nacosProps.put("namespace", properties.getNamespace());
        }
        // 选填：用户名密码
        if (properties.getUsername() != null) {
            nacosProps.put("username", properties.getUsername());
        }
        if (properties.getPassword() != null) {
            nacosProps.put("password", properties.getPassword());
        }

        try {
            ConfigService configService = NacosFactory.createConfigService(nacosProps);
            logger.info("动态线程池，注册器（Nacos）链接初始化完成。Address: {}", properties.getServerAddr());
            return configService;
        } catch (NacosException e) {
            logger.error("动态线程池 Nacos 初始化失败", e);
            throw new RuntimeException("Init Nacos ConfigService Failed", e);
        }
    }

    @Bean
    public IRegistry registry( ConfigService configService, DynamicThreadPoolAutoProperties properties) {
        return new NacosRegistry(configService, properties);
    }

    @Bean("dynamicThreadPoolService")
    public DynamicThreadPoolService dynamicThreadPoolService(ApplicationContext applicationContext, Map<String, ThreadPoolExecutor> threadPoolExecutorMap,ConfigService configService) {
        applicationName = applicationContext.getEnvironment().getProperty("spring.application.name");

        if (StringUtils.isBlank(applicationName)){
            applicationName = "缺省的";
            logger.warn("动态线程池，启动提示。SpringBoot 应用未配置 spring.application.name 无法获取到应用名称！");
        }

        Set<String> threadPoolKeys = threadPoolExecutorMap.keySet();
        for (String threadPoolKey : threadPoolKeys) {
            // 1. 构造 Nacos 的 Data ID
            // 建议 Data ID 格式保持统一，例如：thread-pool-config-APP_NAME-POOL_KEY.json
            String dataId = RegistryEnumVO.THREAD_POOL_CONFIG_PARAMETER_LIST_KEY.getKey() + "_" + applicationName + "_" + threadPoolKey;
            String group = "dynamic-thread-pool"; // Nacos 默认组，或者用你自己的组

            try {
                // 2. 从 Nacos 获取配置内容 (字符串)
                // 参数：Data ID, Group, 超时时间(ms)
                String configContent = configService.getConfig(dataId, group, 3000);

                // 3. 判空 (Nacos 若没配置会返回 null 或 抛异常，视版本而定，通常判 null 即可)
                if (configContent == null || configContent.trim().isEmpty()) {
                    continue;
                }

                // 4. 反序列化：将 JSON 字符串转为 ThreadPoolConfigEntity 对象
                ThreadPoolConfigEntity threadPoolConfigEntity = JSON.parseObject(configContent, ThreadPoolConfigEntity.class);

                // 5. 设置线程池参数 (原有逻辑)
                if (threadPoolConfigEntity != null) {
                    ThreadPoolExecutor threadPoolExecutor = threadPoolExecutorMap.get(threadPoolKey);
                    threadPoolExecutor.setCorePoolSize(threadPoolConfigEntity.getCorePoolSize());
                    threadPoolExecutor.setMaximumPoolSize(threadPoolConfigEntity.getMaximumPoolSize());
                }

            } catch (Exception e) {
                logger.error("从 Nacos 获取线程池配置失败, dataId: {}", dataId, e);
            }
        }

        logger.info("线程池信息：{}", JSON.toJSONString(threadPoolExecutorMap.keySet()));

        return new DynamicThreadPoolService(threadPoolExecutorMap, applicationName);
    }

    @Bean
    public ThreadPoolDataReportJob threadPoolDataReportJob(DynamicThreadPoolService dynamicThreadPoolService, IRegistry registry) {
        return new ThreadPoolDataReportJob(dynamicThreadPoolService, registry);
    }

    @Bean
    public ThreadPoolConfigAdjustListener threadPoolConfigAdjustListener(
            IDynamicThreadPoolService dynamicThreadPoolService,
            IRegistry registry,
            ConfigService configService, // 注入 Nacos ConfigService
            DynamicThreadPoolAutoProperties properties) throws NacosException {

        // 1. 创建监听器实例
        ThreadPoolConfigAdjustListener listener = new ThreadPoolConfigAdjustListener(dynamicThreadPoolService, registry);

        // 2. 获取监听的 DataId 和 Group (保持与你在 Nacos 控制台配置的一致)
        // 假设 DataId 规则是: 应用名-thread-pool-config
        String dataId =THREAD_POOL_CONFIG_LIST_KEY.getKey();
        String group = properties.getGroup(); // 默认 DEFAULT_GROUP

        // 3. 注册监听器到 Nacos
        configService.addListener(dataId, group, listener);

        logger.info("动态线程池 Nacos 监听器注册成功, DataId: {}", dataId);

        return listener;
    }

}
