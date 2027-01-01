package com.itxinfei.callcenter.platform.util;

import lombok.Getter;
import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.event.ApplicationStartingEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.stereotype.Component;

/**
 * Spring工具类
 *
 * @author itxinfei（心飞为你飞）
 */
@Component
public class SpringUtil extends cn.hutool.extra.spring.SpringUtil implements ApplicationListener<ApplicationStartingEvent> {

    @Getter
    private static SpringApplication springApplication;

    /**
     * 是否存在bean
     *
     * @author itxinfei（心飞为你飞）
     * @param beanId bean名称
     * @return 是否存在
     **/
    public static boolean isExistBean(String beanId) {
        return getBeanFactory().containsBean(beanId);
    }

    /**
     * 是否存在bean
     *
     * @author itxinfei（心飞为你飞）
     * @param clazz Bean类
     * @return 是否存在
     **/
    public static <T> boolean isExistBean(Class<T> clazz) {
        try {
            getBean(clazz);
            return true;
        } catch (NoSuchBeanDefinitionException e){
            return false;
        }
    }

    /**
     * 动态注册单例 bean（如接口文档多分组 GroupedOpenApi）
     *
     * @param beanName bean名称
     * @param bean     bean实例
     */
    public static void registerBean(String beanName, Object bean) {
        ListableBeanFactory beanFactory = getBeanFactory();
        if (beanFactory instanceof ConfigurableListableBeanFactory registry) {
            registry.registerSingleton(beanName, bean);
            return;
        }
        throw new IllegalStateException("当前 BeanFactory 不支持动态注册单例：" + beanFactory.getClass().getName());
    }

    /**
     * 获取主类
     *
     * @author itxinfei（心飞为你飞）
     * @return 主类
     **/
    public static Class<?> getMainClass(){
        return springApplication.getMainApplicationClass();
    }

    @Override
    public void onApplicationEvent(ApplicationStartingEvent event) {
        springApplication = event.getSpringApplication();
    }

}

