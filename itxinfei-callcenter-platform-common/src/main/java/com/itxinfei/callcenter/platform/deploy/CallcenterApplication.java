package com.itxinfei.callcenter.platform.deploy;

import com.itxinfei.callcenter.platform.util.Fc;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ApplicationListener;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.SimpleCommandLinePropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Properties;
import java.util.ServiceLoader;

/**
 * 单体/微服务统一启动器：负责环境归一、本机信息注入与部署扩展点加载。
 * 替代原 jpower JpowerApplication，语义保持一致。
 *
 * @author itxinfei
 */
public final class CallcenterApplication {

    private static final Logger log = LoggerFactory.getLogger(CallcenterApplication.class);

    /** 平台版本标识，仅用于部署属性展示 */
    private static final String VERSION = "1.0.9";

    private static final List<String> SUPPORTED_PROFILES = Arrays.asList("dev", "test", "prod");

    private CallcenterApplication() {
    }

    public static ConfigurableApplicationContext run(String appName, Class<?> source, String... args) {
        Assert.hasText(appName, "启动器(appName)不能为空");
        SpringApplication application = springApplicationBuilder(appName, source, args);
        ConfigurableApplicationContext context = application.run(args);
        log.info("启动成功：appName={}，profiles={}，port={}", appName,
                context.getEnvironment().getActiveProfiles(),
                context.getEnvironment().getProperty("server.port"));
        return context;
    }

    private static SpringApplication springApplicationBuilder(String appName, Class<?> source, String[] args) {
        try {
            SpringApplicationBuilder builder = new SpringApplicationBuilder(source);
            StandardEnvironment environment = new StandardEnvironment();
            MutablePropertySources propertySources = environment.getPropertySources();
            propertySources.addFirst(new SimpleCommandLinePropertySource(args));
            propertySources.addLast(new MapPropertySource("systemProperties", environment.getSystemProperties()));
            propertySources.addLast(new SystemEnvironmentPropertySource("systemEnvironment", environment.getSystemEnvironment()));

            List<String> activeProfiles = new ArrayList<>(Arrays.asList(environment.getActiveProfiles()));
            List<String> validProfiles = new ArrayList<>(SUPPORTED_PROFILES);
            validProfiles.retainAll(activeProfiles);
            String effectiveProfile;
            if (validProfiles.isEmpty()) {
                effectiveProfile = "dev";
                builder.profiles(effectiveProfile);
            } else if (validProfiles.size() == 1) {
                effectiveProfile = validProfiles.get(0);
                builder.profiles(effectiveProfile);
            } else {
                throw new RuntimeException("存在多个环境变量：" + StringUtils.arrayToCommaDelimitedString(activeProfiles.toArray(new String[0])));
            }

            InetAddress localHost = InetAddress.getLocalHost();
            Properties properties = System.getProperties();
            properties.setProperty("itxinfei-callcenter.applicationName", appName);
            properties.setProperty("itxinfei-callcenter.hostName", Fc.toStr(localHost.getHostName(), "127.0.0.1"));
            properties.setProperty("itxinfei-callcenter.ip", Fc.toStr(localHost.getHostAddress(), "127.0.0.1"));
            properties.setProperty("itxinfei-callcenter.env", effectiveProfile);
            properties.setProperty("itxinfei-callcenter.version", VERSION);
            properties.setProperty("itxinfei-callcenter.mainPackages", source.getPackageName());
            // 聚合启动（boot / 各 *StartApplication）下多个模块都带 @EnableFeignClients，
            // 同一服务名的多个 FeignClient 会重复注册同名 FeignClientSpecification；
            // Boot 4 默认禁止 BeanDefinition 覆盖，不注入该默认值会直接启动失败。
            // 平台部署配置 itxinfei-callcenter-deploy.yml 本来就是"允许覆盖"，这里对齐成统一默认，
            // 外部显式设置（-Dspring.main.allow-bean-definition-overriding=false）仍可覆盖。
            if (properties.getProperty("spring.main.allow-bean-definition-overriding") == null) {
                properties.setProperty("spring.main.allow-bean-definition-overriding", "true");
            }
            // 接口文档：原 jpower SwaggerDeployServiceImpl 通过 DeployService SPI 注入，现由启动器直接注入
            properties.setProperty("knife4j.enable", "true");
            if ("prod".equals(effectiveProfile)) {
                properties.setProperty("knife4j.production", "true");
            }

            SpringApplication application = builder.build();
            application.addListeners((ApplicationListener<org.springframework.boot.context.event.ApplicationEnvironmentPreparedEvent>) event -> {
                List<DeployService> services = new ArrayList<>();
                ServiceLoader.load(DeployService.class).forEach(services::add);
                services.stream()
                        .sorted(Comparator.comparing(DeployService::getOrder))
                        .forEach(service -> service.deploy(application, event.getEnvironment(), appName, effectiveProfile));
            });
            return application;
        } catch (UnknownHostException e) {
            throw new IllegalStateException("无法获取本机信息", e);
        }
    }
}
