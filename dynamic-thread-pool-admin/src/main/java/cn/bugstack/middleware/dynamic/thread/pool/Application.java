package cn.bugstack.middleware.dynamic.thread.pool;

import com.alibaba.nacos.api.NacosFactory;
import com.alibaba.nacos.api.annotation.NacosProperties;
import com.alibaba.nacos.api.config.ConfigService;
import com.alibaba.nacos.api.exception.NacosException;
import lombok.Data;
import org.springframework.beans.factory.annotation.Configurable;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Properties;

@SpringBootApplication
@Configurable
public class Application {

    public static void main(String[] args) {
        SpringApplication.run(Application.class);
    }

    @Configuration
    @EnableConfigurationProperties(NacosConfig.NacosConfigProperties.class)
    public static class NacosConfig {
        @Bean("dynamicThreadConfigService")
        public ConfigService configService(NacosConfigProperties properties) {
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
                return configService;
            } catch (NacosException e) {
                throw new RuntimeException("Init Nacos ConfigService Failed", e);
            }
        }

        @Data
        @ConfigurationProperties(prefix = "dynamic.thread.pool.config", ignoreInvalidFields = true)
        public static class NacosConfigProperties {

            /**
             * 状态；open = 开启、close 关闭
             */
            private boolean enable;
            /**
             * Nacos 服务地址 (例如: 127.0.0.1:8848)
             */
            private String serverAddr;

            /**
             * 命名空间 ID (默认 public)
             */
            private String namespace;

            /**
             * 组名 (默认 DEFAULT_GROUP)
             */
            private String group = "DEFAULT_GROUP";
            /**
             * 访问用户名 (可选)
             */
            private String username;
            /**
             * 访问密码 (可选)
             */
            private String password;
            /**
             * 设置连接池的大小，默认为64
             */
            private int poolSize = 64;
            /**
             * 设置连接池的最小空闲连接数，默认为10
             */
            private int minIdleSize = 10;
            /**
             * 设置连接的最大空闲时间（单位：毫秒），超过该时间的空闲连接将被关闭，默认为10000
             */
            private int idleTimeout = 10000;
            /**
             * 设置连接超时时间（单位：毫秒），默认为10000
             */
            private int connectTimeout = 10000;
            /**
             * 设置连接重试次数，默认为3
             */
            private int retryAttempts = 3;
            /**
             * 设置连接重试的间隔时间（单位：毫秒），默认为1000
             */
            private int retryInterval = 1000;
            /**
             * 设置定期检查连接是否可用的时间间隔（单位：毫秒），默认为0，表示不进行定期检查
             */
            private int pingInterval = 0;
            /**
             * 设置是否保持长连接，默认为true
             */
            private boolean keepAlive = true;
        }
    }

    }
