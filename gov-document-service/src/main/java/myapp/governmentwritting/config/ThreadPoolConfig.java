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


    public static final String HEAVY_CPU_EXECUTOR = "heavyCpuExecutor";
    public static final String DATA_EXECUTOR = "dataExecutor";


    /**
     * 2. 重度外部计算线程池 (专门用于 LibreOffice 转换)
     * 企业级真实考量：
     * LibreOffice 转换不是普通的 Java 线程内计算，它会在 OS 层面 fork 外部进程 (soffice.bin)！
     * 如果放任开启 16 个甚至 32 个转换线程，不仅瞬间吃掉几个 G 的内存，而且 16 个进程同时抢夺 8 个 CPU 核心，
     * 必定导致服务器负载瞬间飙升（Load Average 爆炸），所有服务全部卡死。
     * 因此，必须严格限制最大并发转换数，把压力压在 JVM 的等待队列里。
     */
    /**
     * @description: 构建专门用于密集型 CPU 计算（如 LibreOffice 格式转换）的受限线程池
     * @author: Leung Chiu Wai
     * @date: 2025-08-27 21:40:55
     * @return: ThreadPoolTaskExecutor 严格限流的异步执行器
     */
    @Bean(HEAVY_CPU_EXECUTOR)
    public ThreadPoolTaskExecutor heavyCpuExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        // 核心线程数：严格控制在 2！只允许 2 个 Word 同时转 PDF
        executor.setCorePoolSize(4);
        // 最大线程数：极限情况最多允许 4 个外部进程同时运行
        executor.setMaxPoolSize(8);
        // 队列：放大到 200。保证 200 个人同时点转换，都不会报错，只是后面的人要多转圈等待十几秒
        executor.setQueueCapacity(200);
        executor.setThreadNamePrefix("LibreOffice-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.initialize();
        return executor;
    }


    /**
     * @description: websocket线程池，用于处理websocket消息，实时推送数据给前端
     * @author: Leung Chiu Wai
     * @date: 2025-08-27 21:40:55
     * @return: ThreadPoolTaskExecutor 严格限流的异步执行器
     */
    @Bean(DATA_EXECUTOR)
    public ThreadPoolTaskExecutor dataExecutor(){
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(8);
        executor.setQueueCapacity(1000);
        executor.setThreadNamePrefix("Data-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.initialize();
        return executor;
    }
}
