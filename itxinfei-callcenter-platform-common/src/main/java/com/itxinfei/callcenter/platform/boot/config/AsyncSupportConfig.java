package com.itxinfei.callcenter.platform.boot.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.task.TaskExecutionAutoConfiguration;
import org.springframework.boot.task.ThreadPoolTaskExecutorBuilder;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.servlet.config.annotation.AsyncSupportConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 异步支持装配：把 Boot 的线程池任务执行器接给 MVC 异步请求（SSE）。
 *
 * <p>这里显式 {@code @EnableAsync}：单体此前依赖 {@code BootStartApplication} 扫描
 * {@code com.itxinfei.callcenter} 时「顺手」把 aster 启动类（带 {@code @EnableAsync}）当配置组件
 * 带进来，异步才生效——能用但脆弱：aster 启动类改名/换条件/调整扫描边界后，boot 的 {@code @Async}
 * 会静默退化为同步（操作日志写库从异步线程退回请求线程，接口 RT 直接受数据库影响）。启用点收归
 * platform-common 后 BOOT 与 CLOUD 各自自洽；裸 {@code @Async} 的默认执行器按 Spring 常量兜底
 * 解析到本类的 {@code taskExecutor}，线程名口径（itxinfei-callcenter-async-*）不变。
 *
 * @author itxinfei（心飞为你飞）
 */
@AutoConfiguration(before = TaskExecutionAutoConfiguration.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@EnableAsync
public class AsyncSupportConfig implements WebMvcConfigurer {

    private final ApplicationContext applicationContext;

    public AsyncSupportConfig(ApplicationContext applicationContext) {
        this.applicationContext = applicationContext;
    }

    @Bean(name = {"applicationTaskExecutor", "taskExecutor"})
    @ConditionalOnMissingBean(name = "applicationTaskExecutor")
    public ThreadPoolTaskExecutor applicationTaskExecutor(ThreadPoolTaskExecutorBuilder builder) {
        return builder.build();
    }

    @Override
    public void configureAsyncSupport(AsyncSupportConfigurer configurer) {
        String executorName = "applicationTaskExecutor";
        if (applicationContext.containsBean(executorName)) {
            configurer.setTaskExecutor(
                    applicationContext.getBean(executorName, AsyncTaskExecutor.class));
        }
    }
}
