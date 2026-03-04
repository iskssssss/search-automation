package com.zhixiaoyuan.search.infrastructure.captcha;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ManualInterventionQueue 单元测试
 * 
 * 测试人工介入队列的功能
 * 
 * @author Search Automation Team
 */
class ManualInterventionQueueTest {
    
    private ManualInterventionQueue queue;
    
    @BeforeEach
    void setUp() {
        queue = new ManualInterventionQueue();
    }
    
    /**
     * 测试：入队和出队
     */
    @Test
    void testEnqueueAndDequeue() throws InterruptedException {
        // Given
        ManualInterventionTask task = ManualInterventionTask.builder()
            .engineName("google")
            .captchaType(CaptchaType.RECAPTCHA_V2)
            .currentUrl("https://www.google.com/search?q=test")
            .screenshot(new byte[]{1, 2, 3})
            .timestamp(Instant.now())
            .build();
        
        // When
        queue.enqueue(task);
        ManualInterventionTask dequeuedTask = queue.dequeue(1, TimeUnit.SECONDS);
        
        // Then
        assertNotNull(dequeuedTask);
        assertEquals(task.getTaskId(), dequeuedTask.getTaskId());
        assertEquals("google", dequeuedTask.getEngineName());
        assertEquals(CaptchaType.RECAPTCHA_V2, dequeuedTask.getCaptchaType());
    }
    
    /**
     * 测试：获取任务
     */
    @Test
    void testGetTask() {
        // Given
        ManualInterventionTask task = ManualInterventionTask.builder()
            .engineName("google")
            .captchaType(CaptchaType.RECAPTCHA_V2)
            .currentUrl("https://www.google.com/search?q=test")
            .screenshot(new byte[]{1, 2, 3})
            .timestamp(Instant.now())
            .build();
        
        queue.enqueue(task);
        
        // When
        ManualInterventionTask retrievedTask = queue.getTask(task.getTaskId());
        
        // Then
        assertNotNull(retrievedTask);
        assertEquals(task.getTaskId(), retrievedTask.getTaskId());
    }
    
    /**
     * 测试：标记任务为已解决
     */
    @Test
    void testMarkResolved() {
        // Given
        ManualInterventionTask task = ManualInterventionTask.builder()
            .engineName("google")
            .captchaType(CaptchaType.RECAPTCHA_V2)
            .currentUrl("https://www.google.com/search?q=test")
            .screenshot(new byte[]{1, 2, 3})
            .timestamp(Instant.now())
            .build();
        
        queue.enqueue(task);
        
        // When
        queue.markResolved(task.getTaskId(), "03AGdBq24PBCbwiDRaS_MJ7owfaF...");
        
        // Then
        ManualInterventionTask retrievedTask = queue.getTask(task.getTaskId());
        assertEquals(ManualInterventionTask.TaskStatus.RESOLVED, retrievedTask.getStatus());
        assertEquals("03AGdBq24PBCbwiDRaS_MJ7owfaF...", retrievedTask.getSolution());
    }
    
    /**
     * 测试：标记任务为失败
     */
    @Test
    void testMarkFailed() {
        // Given
        ManualInterventionTask task = ManualInterventionTask.builder()
            .engineName("google")
            .captchaType(CaptchaType.RECAPTCHA_V2)
            .currentUrl("https://www.google.com/search?q=test")
            .screenshot(new byte[]{1, 2, 3})
            .timestamp(Instant.now())
            .build();
        
        queue.enqueue(task);
        
        // When
        queue.markFailed(task.getTaskId());
        
        // Then
        ManualInterventionTask retrievedTask = queue.getTask(task.getTaskId());
        assertEquals(ManualInterventionTask.TaskStatus.FAILED, retrievedTask.getStatus());
    }
    
    /**
     * 测试：等待任务完成 - 成功场景
     */
    @Test
    void testWaitForResolution_Success() throws InterruptedException {
        // Given
        ManualInterventionTask task = ManualInterventionTask.builder()
            .engineName("google")
            .captchaType(CaptchaType.RECAPTCHA_V2)
            .currentUrl("https://www.google.com/search?q=test")
            .screenshot(new byte[]{1, 2, 3})
            .timestamp(Instant.now())
            .build();
        
        queue.enqueue(task);
        
        // 在另一个线程中标记任务为已解决
        new Thread(() -> {
            try {
                Thread.sleep(1000);
                queue.markResolved(task.getTaskId(), "solution");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }).start();
        
        // When
        boolean resolved = queue.waitForResolution(task.getTaskId(), 5);
        
        // Then
        assertTrue(resolved);
    }
    
    /**
     * 测试：等待任务完成 - 超时场景
     */
    @Test
    void testWaitForResolution_Timeout() {
        // Given
        ManualInterventionTask task = ManualInterventionTask.builder()
            .engineName("google")
            .captchaType(CaptchaType.RECAPTCHA_V2)
            .currentUrl("https://www.google.com/search?q=test")
            .screenshot(new byte[]{1, 2, 3})
            .timestamp(Instant.now())
            .build();
        
        queue.enqueue(task);
        
        // When
        boolean resolved = queue.waitForResolution(task.getTaskId(), 1);
        
        // Then
        assertFalse(resolved);
        
        ManualInterventionTask retrievedTask = queue.getTask(task.getTaskId());
        assertEquals(ManualInterventionTask.TaskStatus.TIMEOUT, retrievedTask.getStatus());
    }
    
    /**
     * 测试：获取待处理任务列表
     */
    @Test
    void testGetPendingTasks() {
        // Given
        ManualInterventionTask task1 = ManualInterventionTask.builder()
            .engineName("google")
            .captchaType(CaptchaType.RECAPTCHA_V2)
            .currentUrl("https://www.google.com/search?q=test1")
            .screenshot(new byte[]{1, 2, 3})
            .timestamp(Instant.now())
            .build();
        
        ManualInterventionTask task2 = ManualInterventionTask.builder()
            .engineName("bing")
            .captchaType(CaptchaType.HCAPTCHA)
            .currentUrl("https://www.bing.com/search?q=test2")
            .screenshot(new byte[]{4, 5, 6})
            .timestamp(Instant.now())
            .build();
        
        queue.enqueue(task1);
        queue.enqueue(task2);
        
        // 标记 task1 为已解决
        queue.markResolved(task1.getTaskId(), "solution");
        
        // When
        List<ManualInterventionTask> pendingTasks = queue.getPendingTasks();
        
        // Then
        assertEquals(1, pendingTasks.size());
        assertEquals(task2.getTaskId(), pendingTasks.get(0).getTaskId());
    }
    
    /**
     * 测试：获取队列大小
     */
    @Test
    void testSize() {
        // Given
        ManualInterventionTask task1 = ManualInterventionTask.builder()
            .engineName("google")
            .captchaType(CaptchaType.RECAPTCHA_V2)
            .currentUrl("https://www.google.com/search?q=test1")
            .screenshot(new byte[]{1, 2, 3})
            .timestamp(Instant.now())
            .build();
        
        ManualInterventionTask task2 = ManualInterventionTask.builder()
            .engineName("bing")
            .captchaType(CaptchaType.HCAPTCHA)
            .currentUrl("https://www.bing.com/search?q=test2")
            .screenshot(new byte[]{4, 5, 6})
            .timestamp(Instant.now())
            .build();
        
        // When
        queue.enqueue(task1);
        queue.enqueue(task2);
        
        // Then
        assertEquals(2, queue.size());
    }
    
    /**
     * 测试：清空队列
     */
    @Test
    void testClear() {
        // Given
        ManualInterventionTask task = ManualInterventionTask.builder()
            .engineName("google")
            .captchaType(CaptchaType.RECAPTCHA_V2)
            .currentUrl("https://www.google.com/search?q=test")
            .screenshot(new byte[]{1, 2, 3})
            .timestamp(Instant.now())
            .build();
        
        queue.enqueue(task);
        
        // When
        queue.clear();
        
        // Then
        assertEquals(0, queue.size());
        assertNull(queue.getTask(task.getTaskId()));
    }
}
