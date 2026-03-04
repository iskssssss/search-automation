package com.zhixiaoyuan.search.infrastructure.aspect;

import com.zhixiaoyuan.search.monitoring.trace.TraceContext;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Aspect
@Component
public class LifecycleAspect {

    private static final Logger log = LoggerFactory.getLogger(LifecycleAspect.class);

    /**
     * 拦截所有 @Scheduled 方法
     */
    @Around("@annotation(scheduled)")
    public Object aroundScheduledTask(
            ProceedingJoinPoint joinPoint,
            Scheduled scheduled
    ) throws Throwable {
        return executeWithTrace(joinPoint, "Scheduled");
    }

    /**
     * 尝试拦截 run()
     */
    @Around("execution(* com.zhixiaoyuan..*.run(..))")
    public Object aroundCommandLineRunner(ProceedingJoinPoint joinPoint) throws Throwable {
        return executeWithTrace(joinPoint, "CommandLineRunner");
    }

    /**
     * 尝试拦截 destroy()
     * 注意：容器关闭阶段可能不会经过代理
     */
    @Around("execution(* com.zhixiaoyuan..*.destroy(..))")
    public Object aroundDisposableBean(ProceedingJoinPoint joinPoint) throws Throwable {
        return executeWithTrace(joinPoint, "DisposableBean");
    }

    /**
     * 容器关闭兜底监听
     */
    @EventListener
    public void onContextClosed(ContextClosedEvent event) {
        try {
            TraceContext.getTraceId();
            log.info("Application context is closing...");
        } finally {
            TraceContext.clear();
        }
    }

    /**
     * 统一执行包装
     */
    private Object executeWithTrace(ProceedingJoinPoint joinPoint, String phase) throws Throwable {
        String method = joinPoint.getSignature().toShortString();

        try {
            TraceContext.getTraceId();
            log.info("[{}] start -> {}", phase, method);

            Object result = joinPoint.proceed();

            log.info("[{}] finish -> {}", phase, method);
            return result;

        } catch (Throwable ex) {
            log.error("[{}] error -> {}", phase, method, ex);
            throw ex;

        } finally {
            TraceContext.clear();
        }
    }
}