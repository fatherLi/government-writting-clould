package myapp.governmentwritting.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

/**
 * @description: ThreadPool配置类，用于项目配置
 * @author: Leung Chiu Wai
 * @date: 2025-07-14 05:59:18
 * @version: 1.0
 */
@Configuration
@EnableAsync // 开启 Spring 异步注解支持
public class ThreadPoolConfig {

    public static final String ASYNC_EXECUTOR = "asyncExecutor";

    /**
     * 1. 核心业务异步线程池 (IO 密集型，用于数据库落盘等)
     * 企业级真实考量：
     * 虽然八股文常背 2N，但在真实混合部署（还有DB、Redis等其他服务）的环境下，
     * 分配 32 个核心线程给单独一个服务的非核心异步业务是极其“野蛮”的。
     * 由于只是做极快响应的异步 Insert 操作，4 个核心线程足以支撑上千 QPS 的落盘吞吐量，
     * 剩下的请求放在较大的队列里排队即可，不与主业务抢夺 CPU 时间片。
     */
    /**
     * @description: 构建用于一般业务异步处理（如：日志落盘）的轻量级 IO 线程池
     * @author: Leung Chiu Wai
     * @date: 2025-07-20 03:50:56
     * @return: ThreadPoolTaskExecutor Spring封装的异步任务执行器
     */
    @Bean(ASYNC_EXECUTOR)
    public ThreadPoolTaskExecutor asyncExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        // 核心线程数：设置为 4，极其克制，绝不拖垮宿主机其他服务
        executor.setCorePoolSize(4);
        // 最大线程数：8，作为防线
        executor.setMaxPoolSize(8);
        // 队列大小：放大到 1000。并发200打进来全部进队列，4个线程慢慢消费，波澜不惊
        executor.setQueueCapacity(1000);
        executor.setThreadNamePrefix("Async-IO-");
        // 队列满后的拒绝策略：由提交任务的线程自己去执行
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.initialize();
        return executor;
    }


}

