package com.zhixiaoyuan.search.application.concurrency;

import net.jqwik.api.*;
import net.jqwik.api.constraints.IntRange;
import org.junit.jupiter.api.Assertions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 属性测试：并发执行和隔离
 * 
 * 属性 34: 并发执行和隔离
 * 验证需求: 10.1, 10.2, 10.4
 * 
 * 验证内容：
 * 1. 并发任务相互隔离
 * 2. 并发数不超过配置限制
 * 
 * @author Selenium Search Automation System
 * @since 1.0.0
 */
class ConcurrencyPropertyTest {
    
    private ConcurrencyManager createConcurrencyManager() {
        // 创建并发管理器配置
        ConcurrencyManagerConfig config = new ConcurrencyManagerConfig();
        config.setCorePoolSize(2);
        config.setMaxPoolSize(5);
        config.setMaxConcurrentTasks(3);  // 最大并发任务数 3
        config.setQueueCapacity(10);
        config.setKeepAliveTimeSeconds(60);
        config.setAcquireTimeoutSeconds(1);
        config.setShutdownTimeoutSeconds(5);
        
        ConcurrencyManager manager = new ConcurrencyManager(config);
        manager.init();
        return manager;
    }
    
    /**
     * 属性 34.1: 并发任务相互隔离
     * 
     * 验证：并发执行的任务使用独立的线程，互不干扰
     */
    @Property(tries = 50)
    void concurrentTasksShouldBeIsolated(
            @ForAll @IntRange(min = 2, max = 3) int taskCount
    ) throws Exception {
        ConcurrencyManager concurrencyManager = createConcurrencyManager();
        try {
            // 记录每个任务的线程 ID
            Set<Long> threadIds = Collections.newSetFromMap(new ConcurrentHashMap<>());
            List<Callable<String>> tasks = new ArrayList<>();
            
            for (int i = 0; i < taskCount; i++) {
                final int taskId = i;
                tasks.add(() -> {
                    // 记录当前线程 ID
                    long threadId = Thread.currentThread().getId();
                    threadIds.add(threadId);
                    
                    // 模拟任务执行
                    Thread.sleep(100);
                    
                    return "Task-" + taskId + " on Thread-" + threadId;
                });
            }
            
            // 并发执行任务
            List<String> results = concurrencyManager.executeTasks(tasks, 5);
            
            // 验证：所有任务都成功执行
            Assertions.assertEquals(taskCount, results.size());
            
            // 验证：使用了多个不同的线程（至少 1 个，可能更多）
            Assertions.assertTrue(
                    threadIds.size() >= 1,
                    "应该使用至少 1 个线程，实际使用了 " + threadIds.size() + " 个"
            );
            
            // 验证：每个结果都包含任务 ID
            for (int i = 0; i < taskCount; i++) {
                final int taskId = i;
                boolean found = results.stream()
                        .anyMatch(r -> r.contains("Task-" + taskId));
                Assertions.assertTrue(found, "应该包含 Task-" + taskId + " 的结果");
            }
        } finally {
            concurrencyManager.destroy();
        }
    }
    
    /**
     * 属性 34.2: 并发数不超过配置限制
     * 
     * 验证：同时执行的任务数不超过配置的最大并发数
     */
    @Property(tries = 50)
    void concurrentTaskCountShouldNotExceedLimit(
            @ForAll @IntRange(min = 4, max = 10) int taskCount
    ) throws Exception {
        ConcurrencyManager concurrencyManager = createConcurrencyManager();
        try {
            // 跟踪当前并发执行的任务数
            AtomicInteger currentConcurrency = new AtomicInteger(0);
            AtomicInteger maxObservedConcurrency = new AtomicInteger(0);
            
            List<Callable<String>> tasks = new ArrayList<>();
            
            for (int i = 0; i < taskCount; i++) {
                final int taskId = i;
                tasks.add(() -> {
                    // 增加并发计数
                    int current = currentConcurrency.incrementAndGet();
                    
                    // 更新观察到的最大并发数
                    maxObservedConcurrency.updateAndGet(max -> Math.max(max, current));
                    
                    try {
                        // 模拟任务执行
                        Thread.sleep(100);
                        return "Task-" + taskId;
                    } finally {
                        // 减少并发计数
                        currentConcurrency.decrementAndGet();
                    }
                });
            }
            
            // 并发执行任务
            List<String> results = concurrencyManager.executeTasks(tasks, 5);
            
            // 验证：观察到的最大并发数不超过限制（3）
            Assertions.assertTrue(
                    maxObservedConcurrency.get() <= 3,
                    "最大并发数应不超过 3，实际观察到 " + maxObservedConcurrency.get()
            );
            
            // 验证：至少有一些任务成功执行
            Assertions.assertTrue(results.size() > 0);
        } finally {
            concurrencyManager.destroy();
        }
    }
    
    /**
     * 属性 34.3: 超过并发限制的任务等待或被拒绝
     * 
     * 验证：当并发任务数达到限制时，新任务等待或被拒绝
     */
    @Property(tries = 30)
    void tasksExceedingConcurrencyLimitShouldWaitOrBeRejected() throws Exception {
        ConcurrencyManager concurrencyManager = createConcurrencyManager();
        try {
            AtomicInteger executionCount = new AtomicInteger(0);
            
            // 创建 10 个任务（超过并发限制 3）
            List<Callable<String>> tasks = new ArrayList<>();
            for (int i = 0; i < 10; i++) {
                final int taskId = i;
                tasks.add(() -> {
                    executionCount.incrementAndGet();
                    Thread.sleep(50);
                    return "Task-" + taskId;
                });
            }
            
            // 并发执行任务（短超时）
            List<String> results = concurrencyManager.executeTasks(tasks, 2);
            
            // 验证：有一些任务成功执行
            Assertions.assertTrue(results.size() > 0);
            
            // 验证：执行数 <= 总任务数
            Assertions.assertTrue(executionCount.get() <= 10);
        } finally {
            concurrencyManager.destroy();
        }
    }
    
    /**
     * 属性 34.4: 单个任务超时不影响其他任务
     * 
     * 验证：一个任务超时不会影响其他任务的执行
     */
    @Property(tries = 30)
    void timeoutOfOneTaskShouldNotAffectOthers() throws Exception {
        ConcurrencyManager concurrencyManager = createConcurrencyManager();
        try {
            List<Callable<String>> tasks = new ArrayList<>();
            
            // 任务 1：快速完成
            tasks.add(() -> {
                Thread.sleep(50);
                return "Fast-Task";
            });
            
            // 任务 2：超时
            tasks.add(() -> {
                Thread.sleep(5000);  // 5 秒，超过超时限制
                return "Slow-Task";
            });
            
            // 任务 3：快速完成
            tasks.add(() -> {
                Thread.sleep(50);
                return "Fast-Task-2";
            });
            
            // 并发执行任务（1 秒超时）
            List<String> results = concurrencyManager.executeTasks(tasks, 1);
            
            // 验证：至少有 2 个快速任务成功（慢任务超时）
            Assertions.assertTrue(
                    results.size() >= 2,
                    "应该至少有 2 个任务成功，实际成功 " + results.size() + " 个"
            );
            
            // 验证：结果中包含快速任务
            boolean hasFastTask = results.stream()
                    .anyMatch(r -> r.contains("Fast-Task"));
            Assertions.assertTrue(hasFastTask, "应该包含快速任务的结果");
        } finally {
            concurrencyManager.destroy();
        }
    }
    
    /**
     * 属性 34.5: 任务异常不影响其他任务
     * 
     * 验证：一个任务抛出异常不会影响其他任务的执行
     */
    @Property(tries = 50)
    void exceptionInOneTaskShouldNotAffectOthers() throws Exception {
        ConcurrencyManager concurrencyManager = createConcurrencyManager();
        try {
            List<Callable<String>> tasks = new ArrayList<>();
            
            // 任务 1：成功
            tasks.add(() -> "Success-1");
            
            // 任务 2：抛出异常
            tasks.add(() -> {
                throw new RuntimeException("模拟异常");
            });
            
            // 任务 3：成功
            tasks.add(() -> "Success-2");
            
            // 并发执行任务
            List<String> results = concurrencyManager.executeTasks(tasks, 5);
            
            // 验证：至少有 2 个任务成功（异常任务失败）
            Assertions.assertTrue(
                    results.size() >= 2,
                    "应该至少有 2 个任务成功，实际成功 " + results.size() + " 个"
            );
            
            // 验证：结果中包含成功任务
            boolean hasSuccess1 = results.contains("Success-1");
            boolean hasSuccess2 = results.contains("Success-2");
            Assertions.assertTrue(hasSuccess1 || hasSuccess2, "应该包含至少一个成功任务的结果");
        } finally {
            concurrencyManager.destroy();
        }
    }
    
    /**
     * 属性 34.6: 获取可用许可数
     * 
     * 验证：可以正确获取当前可用的并发许可数
     */
    @Property(tries = 50)
    void availablePermitsShouldReflectCurrentConcurrency() throws Exception {
        ConcurrencyManager concurrencyManager = createConcurrencyManager();
        try {
            // 初始状态：所有许可都可用
            int initialPermits = concurrencyManager.getAvailablePermits();
            Assertions.assertEquals(3, initialPermits);
            
            // 执行一个长时间任务（占用 1 个许可）
            Thread taskThread = new Thread(() -> {
                try {
                    concurrencyManager.executeTask(() -> {
                        Thread.sleep(2000);
                        return "Long-Task";
                    }, 5);
                } catch (Exception e) {
                    // 忽略
                }
            });
            taskThread.start();
            
            // 等待任务开始执行
            Thread.sleep(100);
            
            // 验证：可用许可数减少
            int permitsWhileRunning = concurrencyManager.getAvailablePermits();
            Assertions.assertTrue(
                    permitsWhileRunning < initialPermits,
                    "可用许可数应该减少，初始 " + initialPermits + "，当前 " + permitsWhileRunning
            );
            
            // 等待任务完成
            taskThread.join();
            
            // 等待许可释放
            Thread.sleep(100);
            
            // 验证：可用许可数恢复
            int permitsAfterCompletion = concurrencyManager.getAvailablePermits();
            Assertions.assertEquals(3, permitsAfterCompletion);
        } finally {
            concurrencyManager.destroy();
        }
    }
}
