package com.itxinfei.callcenter.system.api.support;

import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.cache.CacheManager;

import java.lang.reflect.Field;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 单测环境下给 hutool {@code SpringUtil} 塞入 mock 容器。
 * <p>
 * {@code CacheUtil} 的静态块会调 {@code SpringUtil.getBean(CacheManager.class)}，
 * 无 Spring 上下文时抛 {@code ExceptionInInitializerError} 并把类永久标记为不可用
 * （后续用例全部 {@code NoClassDefFoundError}）。用法：
 * <pre>{@code @BeforeAll static void setUp() { SpringUtilStub.install(); }}</pre>
 */
public final class SpringUtilStub {

    private SpringUtilStub() {
    }

    public static synchronized ConfigurableListableBeanFactory install() {
        try {
            Class<?> hutool = Class.forName("cn.hutool.extra.spring.SpringUtil");
            Field beanFactoryField = hutool.getDeclaredField("beanFactory");
            beanFactoryField.setAccessible(true);
            if (beanFactoryField.get(null) instanceof ConfigurableListableBeanFactory existing) {
                return existing; // 同一 JVM fork 内多个测试类复用
            }

            ConfigurableListableBeanFactory factory = mock(ConfigurableListableBeanFactory.class);
            when(factory.getBean(CacheManager.class)).thenReturn(mock(CacheManager.class));
            when(factory.containsBean(anyString())).thenReturn(false);
            when(factory.getBeanNamesForType(any(Class.class))).thenReturn(new String[0]);

            Field applicationContextField = hutool.getDeclaredField("applicationContext");
            applicationContextField.setAccessible(true);

            beanFactoryField.set(null, factory);
            applicationContextField.set(null, mock(org.springframework.context.ApplicationContext.class));
            return factory;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("注入 hutool SpringUtil 失败", e);
        }
    }
}
