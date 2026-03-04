package com.zhixiaoyuan.search.application.concurrency;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * 并发管理器
 * 
 * 负责管理并发搜索任务的执行，支持：
 * - 线程池管理（核心/最大线程数）
 * - 并发限制（Semaphore）
 * - 并发任务执行和超时控制
 * - 任务隔离和资源管理
 * 
 * 需求：10.1, 10.4
 * 
 * @author Selenium Search Automation System
 * @since 1.0.0
 */
@Component
public class ConcurrencyManager implements ApplicationRunner, DisposableBean {

    private static final Logger logger = LoggerFactory.getLogger(ConcurrencyManager.class);

    /**
     * 线程池执行器
     */
    private ExecutorService executorService;

    /**
     * 并发限制信号量
     */
    private Semaphore concurrencyLimiter;

    /**
     * 配置对象
     */
    private final ConcurrencyManagerConfig config;

    /**
     * 构造函数
     *
     * @param config 并发管理器配置对象
     */
    public ConcurrencyManager(ConcurrencyManagerConfig config) {
        this.config = config;
    }

    /**
     * 执行单个并发任务
     *
     * @param task           任务（Callable）
     * @param timeoutSeconds 超时时间（秒）
     * @param <T>            返回类型
     * @return 任务结果
     * @throws Exception 如果任务执行失败或超时
     */
    public <T> T executeTask(Callable<T> task, long timeoutSeconds) throws Exception {
        // 获取并发许可
        boolean acquired = concurrencyLimiter.tryAcquire(
                config.getAcquireTimeoutSeconds(),
                TimeUnit.SECONDS
        );

        if (!acquired) {
            throw new RejectedExecutionException("无法获取并发许可，当前并发任务数已达上限: " + config.getMaxConcurrentTasks());
        }

        try {
            logger.debug("开始执行并发任务: availablePermits={}", concurrencyLimiter.availablePermits());

            // 提交任务到线程池
            Future<T> future = executorService.submit(task);

            // 等待任务完成（带超时）
            try {
                T result = future.get(timeoutSeconds, TimeUnit.SECONDS);
                logger.debug("并发任务执行成功");
                return result;

            } catch (TimeoutException e) {
                // 超时，取消任务
                future.cancel(true);
                logger.warn("并发任务执行超时: timeoutSeconds={}", timeoutSeconds);
                throw new TimeoutException("任务执行超时: " + timeoutSeconds + " 秒");

            } catch (ExecutionException e) {
                // 任务执行异常
                logger.error("并发任务执行失败", e.getCause());
                throw (Exception) e.getCause();
            }

        } finally {
            // 释放并发许可
            concurrencyLimiter.release();
            logger.debug("释放并发许可: availablePermits={}", concurrencyLimiter.availablePermits());
        }
    }

    /**
     * 执行多个并发任务（批量执行）
     *
     * @param tasks          任务列表（Callable）
     * @param timeoutSeconds 每个任务的超时时间（秒）
     * @param <T>            返回类型
     * @return 任务结果列表
     * @throws InterruptedException 如果等待被中断
     */
    public <T> List<T> executeTasks(List<Callable<T>> tasks, long timeoutSeconds) throws InterruptedException {
        List<Future<T>> futures = new ArrayList<>();
        List<T> results = new ArrayList<>();

        logger.info("开始批量执行并发任务: taskCount={}, timeoutSeconds={}", tasks.size(), timeoutSeconds);

        // 提交所有任务
        for (Callable<T> task : tasks) {
            // 获取并发许可
            boolean acquired = concurrencyLimiter.tryAcquire(
                    config.getAcquireTimeoutSeconds(),
                    TimeUnit.SECONDS
            );

            if (!acquired) {
                logger.warn("无法获取并发许可，跳过任务");
                continue;
            }

            try {
                // 包装任务，确保释放许可
                Callable<T> wrappedTask = () -> {
                    try {
                        return task.call();
                    } finally {
                        concurrencyLimiter.release();
                    }
                };

                Future<T> future = executorService.submit(wrappedTask);
                futures.add(future);

            } catch (Exception e) {
                // 提交失败，释放许可
                concurrencyLimiter.release();
                logger.error("任务提交失败", e);
            }
        }

        // 收集所有任务结果
        for (Future<T> future : futures) {
            try {
                T result = future.get(timeoutSeconds, TimeUnit.SECONDS);
                results.add(result);

            } catch (TimeoutException e) {
                // 超时，取消任务
                future.cancel(true);
                logger.warn("任务执行超时");

            } catch (ExecutionException e) {
                // 任务执行异常
                logger.error("任务执行失败", e.getCause());
            }
        }

        logger.info("批量并发任务执行完成: totalTasks={}, successfulTasks={}", tasks.size(), results.size());

        return results;
    }

    /**
     * 执行多个并发任务（使用 CompletableFuture）
     *
     * @param tasks          任务列表（Supplier）
     * @param timeoutSeconds 总超时时间（秒）
     * @param <T>            返回类型
     * @return 任务结果列表
     */
    public <T> List<T> executeTasksAsync(List<Supplier<T>> tasks, long timeoutSeconds) {
        logger.info("开始异步批量执行并发任务: taskCount={}, timeoutSeconds={}", tasks.size(), timeoutSeconds);

        // 创建 CompletableFuture 列表
        List<CompletableFuture<T>> futures = tasks.stream()
                .map(task -> CompletableFuture.supplyAsync(() -> {
                    // 获取并发许可
                    try {
                        boolean acquired = concurrencyLimiter.tryAcquire(
                                config.getAcquireTimeoutSeconds(),
                                TimeUnit.SECONDS
                        );

                        if (!acquired) {
                            throw new RejectedExecutionException("无法获取并发许可");
                        }

                        try {
                            return task.get();
                        } finally {
                            concurrencyLimiter.release();
                        }

                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException("任务被中断", e);
                    }
                }, executorService))
                .collect(Collectors.toList());

        // 等待所有任务完成
        CompletableFuture<Void> allOf = CompletableFuture.allOf(
                futures.toArray(new CompletableFuture[0])
        );

        try {
            // 带超时等待
            allOf.get(timeoutSeconds, TimeUnit.SECONDS);

        } catch (TimeoutException e) {
            logger.warn("批量任务执行超时，取消未完成的任务");
            futures.forEach(f -> f.cancel(true));

        } catch (Exception e) {
            logger.error("批量任务执行失败", e);
        }

        // 收集成功的结果
        List<T> results = futures.stream()
                .filter(f -> f.isDone() && !f.isCompletedExceptionally())
                .map(f -> {
                    try {
                        return f.get();
                    } catch (Exception e) {
                        return null;
                    }
                })
                .filter(r -> r != null)
                .toList();

        logger.info("异步批量并发任务执行完成: totalTasks={}, successfulTasks={}", tasks.size(), results.size());

        return results;
    }

    /**
     * 获取当前活跃任务数
     *
     * @return 活跃任务数
     */
    public int getActiveTaskCount() {
        if (executorService instanceof ThreadPoolExecutor) {
            return ((ThreadPoolExecutor) executorService).getActiveCount();
        }
        return 0;
    }

    /**
     * 获取当前可用的并发许可数
     *
     * @return 可用许可数
     */
    public int getAvailablePermits() {
        return concurrencyLimiter.availablePermits();
    }

    /**
     * 获取线程池统计信息
     *
     * @return 统计信息字符串
     */
    public String getThreadPoolStatistics() {
        if (executorService instanceof ThreadPoolExecutor) {
            ThreadPoolExecutor tpe = (ThreadPoolExecutor) executorService;

            return String.format(
                    "ThreadPool Statistics [activeCount=%d, poolSize=%d, corePoolSize=%d, maxPoolSize=%d, queueSize=%d, completedTaskCount=%d, availablePermits=%d]",
                    tpe.getActiveCount(),
                    tpe.getPoolSize(),
                    tpe.getCorePoolSize(),
                    tpe.getMaximumPoolSize(),
                    tpe.getQueue().size(),
                    tpe.getCompletedTaskCount(),
                    concurrencyLimiter.availablePermits()
            );
        }

        return "ThreadPool Statistics [unavailable]";
    }

    /**
     * 初始化线程池和信号量
     */
    @Override
    public void run(ApplicationArguments args) throws Exception {
        // 创建线程池
        this.executorService = new ThreadPoolExecutor(
                config.getCorePoolSize(),
                config.getMaxPoolSize(),
                config.getKeepAliveTimeSeconds(),
                TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(config.getQueueCapacity()),
                new ThreadFactory() {
                    private int counter = 0;

                    @Override
                    public Thread newThread(Runnable r) {
                        Thread thread = new Thread(r);
                        thread.setName("search-worker-" + (++counter));
                        thread.setDaemon(false);
                        return thread;
                    }
                },
                new ThreadPoolExecutor.CallerRunsPolicy()  // 拒绝策略：调用者运行
        );

        // 创建并发限制信号量
        this.concurrencyLimiter = new Semaphore(config.getMaxConcurrentTasks());

        logger.info("ConcurrencyManager 初始化完成: corePoolSize={}, maxPoolSize={}, maxConcurrentTasks={}, queueCapacity={}",
                config.getCorePoolSize(), config.getMaxPoolSize(),
                config.getMaxConcurrentTasks(), config.getQueueCapacity());
    }

    /**
     * 销毁线程池
     */
    @Override
    public void destroy() {
        logger.info("关闭 ConcurrencyManager");

        if (executorService != null && !executorService.isShutdown()) {
            executorService.shutdown();

            try {
                // 等待所有任务完成
                if (!executorService.awaitTermination(config.getShutdownTimeoutSeconds(), TimeUnit.SECONDS)) {
                    // 超时后强制关闭
                    logger.warn("线程池关闭超时，强制关闭");
                    executorService.shutdownNow();
                }
            } catch (InterruptedException e) {
                logger.error("线程池关闭被中断", e);
                executorService.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
    }
}
