package cn.bugstack.middleware.dynamic.thread.pool.trigger;

import cn.bugstack.middleware.dynamic.thread.pool.entity.ThreadPoolConfigEntity;
import cn.bugstack.middleware.dynamic.thread.pool.types.Response;
import com.alibaba.fastjson.JSON;
import com.alibaba.nacos.api.config.ConfigService;
import com.alibaba.nacos.api.config.ConfigType;
import com.alibaba.nacos.api.exception.NacosException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Slf4j
@RestController()
@CrossOrigin("*")
@RequestMapping("/api/v1/dynamic/thread/pool/")
public class DynamicThreadPoolController {

    @Resource
    private ConfigService configService;

    /**
     * 查询线程池数据
     * curl --request GET \
     * --url 'http://localhost:8089/api/v1/dynamic/thread/pool/query_thread_pool_list'
     */
    @RequestMapping(value = "query_thread_pool_list", method = RequestMethod.GET)
    public Response<List<ThreadPoolConfigEntity>> queryThreadPoolList() {
        try {
            String configContent = configService.getConfig("THREAD_POOL_CONFIG_LIST_KEY", "dynamic-thread-pool", 3000);
            List<ThreadPoolConfigEntity> threadPoolConfigEntities = new ArrayList<>();

            if (configContent != null && !configContent.isEmpty()) {
                // 关键步骤：将 JSON 字符串解析为 List 对象
                threadPoolConfigEntities = JSON.parseArray(configContent, ThreadPoolConfigEntity.class);
            }
            return Response.<List<ThreadPoolConfigEntity>>builder()
                    .code(Response.Code.SUCCESS.getCode())
                    .info(Response.Code.SUCCESS.getInfo())
                    .data(threadPoolConfigEntities)
                    .build();
        } catch (Exception e) {
            log.error("查询线程池数据异常", e);
            return Response.<List<ThreadPoolConfigEntity>>builder()
                    .code(Response.Code.UN_ERROR.getCode())
                    .info(Response.Code.UN_ERROR.getInfo())
                    .build();
        }
    }

    /**
     * 查询线程池配置
     * curl --request GET \
     * --url 'http://localhost:8089/api/v1/dynamic/thread/pool/query_thread_pool_config?appName=dynamic-thread-pool-test-app&threadPoolName=threadPoolExecutor'
     */
    @RequestMapping(value = "query_thread_pool_config", method = RequestMethod.GET)
    public Response<ThreadPoolConfigEntity> queryThreadPoolConfig(@RequestParam String appName, @RequestParam String threadPoolName) {
        try {
            String dataId = "THREAD_POOL_CONFIG_PARAMETER_LIST_KEY" + "_" + appName + "_" + threadPoolName;
            String configContent = configService.getConfig(dataId, "dynamic-thread-pool", 3000);
            ThreadPoolConfigEntity threadPoolConfigEntity = null;

            if (configContent != null && !configContent.trim().isEmpty()) {
                String jsonStr = configContent.trim();

                // 【核心修复】判断是数组还是对象
                if (jsonStr.startsWith("[")) {
                    // 如果是数组，解析为 List 并取第一个
                    List<ThreadPoolConfigEntity> list = JSON.parseArray(jsonStr, ThreadPoolConfigEntity.class);
                    if (list != null && !list.isEmpty()) {
                        threadPoolConfigEntity = list.get(0);
                    }
                } else {
                    // 否则当作普通对象解析
                    threadPoolConfigEntity = JSON.parseObject(jsonStr, ThreadPoolConfigEntity.class);
                }
            }
            return Response.<ThreadPoolConfigEntity>builder()
                    .code(Response.Code.SUCCESS.getCode())
                    .info(Response.Code.SUCCESS.getInfo())
                    .data(threadPoolConfigEntity)
                    .build();
        } catch (Exception e) {
            log.error("查询线程池配置异常", e);
            return Response.<ThreadPoolConfigEntity>builder()
                    .code(Response.Code.UN_ERROR.getCode())
                    .info(Response.Code.UN_ERROR.getInfo())
                    .build();
        }
    }

    /**
     * 修改线程池配置
     * curl --request POST \
     * --url http://localhost:8089/api/v1/dynamic/thread/pool/update_thread_pool_config \
     * --header 'content-type: application/json' \
     * --data '{
     * "appName":"dynamic-thread-pool-test-app",
     * "threadPoolName": "threadPoolExecutor",
     * "corePoolSize": 1,
     * "maximumPoolSize": 10
     * }'
     */
    @RequestMapping(value = "update_thread_pool_config", method = RequestMethod.POST)
    public Response<Boolean> updateThreadPoolConfig(@RequestBody ThreadPoolConfigEntity request) {
        try {
            log.info("修改线程池配置开始 {} {} {}", request.getAppName(), request.getThreadPoolName(), JSON.toJSONString(request));
            String dataId = "THREAD_POOL_CONFIG_LIST_KEY";
            List<ThreadPoolConfigEntity> configList = Collections.singletonList(request);
            String content = JSON.toJSONString(configList);
            try {
                // 4. 发布配置 (这就是 Nacos 的 "Publish")
                // 参数：dataId, group, content, type
                boolean isPublished = configService.publishConfig(dataId, "dynamic-thread-pool", content, ConfigType.JSON.getType());

                if (isPublished) {
                    log.info("Nacos 配置推送成功, dataId: {}", dataId);
                } else {
                    log.error("Nacos 配置推送失败");
                }
            } catch (NacosException e) {
                log.error("Nacos 发布异常", e);
            }
            log.info("修改线程池配置完成 {} {}", request.getAppName(), request.getThreadPoolName());
            return Response.<Boolean>builder()
                    .code(Response.Code.SUCCESS.getCode())
                    .info(Response.Code.SUCCESS.getInfo())
                    .data(true)
                    .build();
        } catch (Exception e) {
            log.error("修改线程池配置异常 {}", JSON.toJSONString(request), e);
            return Response.<Boolean>builder()
                    .code(Response.Code.UN_ERROR.getCode())
                    .info(Response.Code.UN_ERROR.getInfo())
                    .data(false)
                    .build();
        }
    }

}
