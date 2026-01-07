package cn.bugstack;

import cn.bugstack.middleware.dynamic.thread.pool.sdk.domain.model.entity.ThreadPoolConfigEntity;
import cn.bugstack.middleware.dynamic.thread.pool.sdk.trigger.listener.ThreadPoolConfigAdjustListener;
import com.alibaba.fastjson.JSON;
import com.alibaba.nacos.api.config.ConfigService;
import com.alibaba.nacos.api.config.ConfigType;
import lombok.extern.slf4j.Slf4j;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;

import javax.annotation.Resource;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;

import static cn.bugstack.middleware.dynamic.thread.pool.sdk.domain.model.valobj.RegistryEnumVO.THREAD_POOL_CONFIG_LIST_KEY;

@Slf4j
@RunWith(SpringRunner.class)
@SpringBootTest
public class ApiTest {

    // 1. 注入 Nacos 的核心服务接口
    @Resource
    private ConfigService configService;

    // 获取配置文件中的 Group，保持一致
    @Value("${dynamic.thread.pool.config.group:DEFAULT_GROUP}")
    private String group;

    @Resource
    private ThreadPoolConfigAdjustListener threadPoolConfigAdjustListener;

    @Test
    public void test_dynamicThreadPoolNacosPublish() throws Exception {
        // 1. 构建配置对象 (模拟你在 Nacos 控制台填写的参数)
        ThreadPoolConfigEntity threadPoolConfigEntity = new ThreadPoolConfigEntity("dynamic-thread-pool-test-app", "threadPoolExecutor01");
        threadPoolConfigEntity.setCorePoolSize(100);     // 修改核心线程数
        threadPoolConfigEntity.setMaximumPoolSize(100); // 修改最大线程数

        // 2. ⚠️关键点：之前的监听器代码是用 JSON.parseArray 解析的，所以这里必须包装成 List
        List<ThreadPoolConfigEntity> configList = Collections.singletonList(threadPoolConfigEntity);

        // 3. 序列化为 JSON 字符串
        String content = JSON.toJSONString(configList);

        // 4. 获取 DataId (必须与 ThreadPoolConfigAdjustListener 中监听的 dataId 一致)

        String dataId = THREAD_POOL_CONFIG_LIST_KEY.getKey();
        log.info("准备向 Nacos 推送配置。DataId: {}, Group: {}, Content: {}", dataId, group, content);

        // 5. 发布配置
        // 参数：dataId, group, content, type
        boolean isPublishOk = configService.publishConfig(dataId, group, content, ConfigType.JSON.getType());

        log.info("Nacos 配置推送结果: {}", isPublishOk);

        // 6. 阻塞主线程，等待 Listener 接收到推送并打印日志
        new CountDownLatch(1).await();
    }
}