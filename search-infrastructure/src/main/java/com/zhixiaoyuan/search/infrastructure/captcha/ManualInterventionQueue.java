package com.zhixiaoyuan.search.infrastructure.captcha;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.*;

/**
 * 人工介入队列
 * 
 * 管理需要人工处理的验证码任务队列
 * 
 * @author Search Automation Team
 */
@Component
public class ManualInterventionQueue {
    
    private static final Logger logger = LoggerFactory.getLogger(ManualInterventionQueue.class);
    
    /**
     * 任务队列（FIFO）
     */
    private final BlockingQueue<ManualInterventionTask> taskQueue = new LinkedBlockingQueue<>();
    
    /**
     * 任务映射（用于快速查找）
     */
    private final Map<String, ManualInterventionTask> taskMap = new ConcurrentHashMap<>();
    
    /**
     * 任务完成信号（用于等待任务完成）
     */
    private final Map<String, CountDownLatch> completionLatches = new ConcurrentHashMap<>();
    
    /**
     * 将任务加入队列
     * 
     * @param task 人工介入任务
     */
    public void enqueue(ManualInterventionTask task) {
        logger.info("将任务加入人工介入队列 [taskId={}, 引擎={}]", 
            task.getTaskId(), task.getEngineName());
        
        taskQueue.offer(task);
        taskMap.put(task.getTaskId(), task);
        completionLatches.put(task.getTaskId(), new CountDownLatch(1));
    }
    
    /**
     * 从队列中取出任务（阻塞）
     * 
     * @return 人工介入任务
     * @throws InterruptedException 如果被中断
     */
    public ManualInterventionTask dequeue() throws InterruptedException {
        return taskQueue.take();
    }
    
    /**
     * 从队列中取出任务（带超时）
     * 
     * @param timeout 超时时间
     * @param unit 时间单位
     * @return 人工介入任务，如果超时则返回 null
     * @throws InterruptedException 如果被中断
     */
    public ManualInterventionTask dequeue(long timeout, TimeUnit unit) throws InterruptedException {
        return taskQueue.poll(timeout, unit);
    }
    
    /**
     * 获取任务
     * 
     * @param taskId 任务 ID
     * @return 人工介入任务，如果不存在则返回 null
     */
    public ManualInterventionTask getTask(String taskId) {
        return taskMap.get(taskId);
    }
    
    /**
     * 标记任务为已解决
     * 
     * @param taskId 任务 ID
     * @param solution 解决方案
     */
    public void markResolved(String taskId, String solution) {
        ManualInterventionTask task = taskMap.get(taskId);
        if (task != null) {
            task.setStatus(ManualInterventionTask.TaskStatus.RESOLVED);
            task.setSolution(solution);
            
            logger.info("任务已标记为已解决 [taskId={}]", taskId);
            
            // 通知等待线程
            CountDownLatch latch = completionLatches.get(taskId);
            if (latch != null) {
                latch.countDown();
            }
        }
    }
    
    /**
     * 标记任务为失败
     * 
     * @param taskId 任务 ID
     */
    public void markFailed(String taskId) {
        ManualInterventionTask task = taskMap.get(taskId);
        if (task != null) {
            task.setStatus(ManualInterventionTask.TaskStatus.FAILED);
            
            logger.warn("任务已标记为失败 [taskId={}]", taskId);
            
            // 通知等待线程
            CountDownLatch latch = completionLatches.get(taskId);
            if (latch != null) {
                latch.countDown();
            }
        }
    }
    
    /**
     * 等待任务完成
     * 
     * @param taskId 任务 ID
     * @param timeoutSeconds 超时时间（秒）
     * @return true 如果任务已完成，false 如果超时
     */
    public boolean waitForResolution(String taskId, int timeoutSeconds) {
        CountDownLatch latch = completionLatches.get(taskId);
        if (latch == null) {
            logger.error("任务不存在 [taskId={}]", taskId);
            return false;
        }
        
        try {
            boolean completed = latch.await(timeoutSeconds, TimeUnit.SECONDS);
            
            if (!completed) {
                // 超时
                ManualInterventionTask task = taskMap.get(taskId);
                if (task != null) {
                    task.setStatus(ManualInterventionTask.TaskStatus.TIMEOUT);
                }
                logger.warn("等待任务完成超时 [taskId={}, 超时={}秒]", taskId, timeoutSeconds);
                return false;
            }
            
            // 检查任务状态
            ManualInterventionTask task = taskMap.get(taskId);
            if (task != null && task.getStatus() == ManualInterventionTask.TaskStatus.RESOLVED) {
                return true;
            }
            
            return false;
            
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.error("等待任务完成被中断 [taskId={}]", taskId, e);
            return false;
        } finally {
            // 清理资源
            completionLatches.remove(taskId);
        }
    }
    
    /**
     * 获取队列大小
     * 
     * @return 队列中的任务数量
     */
    public int size() {
        return taskQueue.size();
    }
    
    /**
     * 获取所有待处理任务
     * 
     * @return 待处理任务列表
     */
    public java.util.List<ManualInterventionTask> getPendingTasks() {
        return taskMap.values().stream()
            .filter(task -> task.getStatus() == ManualInterventionTask.TaskStatus.PENDING)
            .toList();
    }
    
    /**
     * 清空队列
     */
    public void clear() {
        taskQueue.clear();
        taskMap.clear();
        completionLatches.clear();
        logger.info("人工介入队列已清空");
    }
}
