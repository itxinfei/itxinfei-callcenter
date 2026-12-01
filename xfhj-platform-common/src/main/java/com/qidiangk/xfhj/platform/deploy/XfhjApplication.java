package com.qidiangk.xfhj.platform.deploy;

import com.qidiangk.xfhj.platform.util.Fc;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.ServiceLoader;

/**
 * 单体/微服务统一启动器：负责环境归一、本机信息注入与部署扩展点加载。
 * 替代原 jpower JpowerApplication，语义保持一致。
 *
 * @author mr.g
 */
public final class XfhjApplication {

    private static final Logger log = LoggerFactory.getLogger(XfhjApplication.class);

    /** 平台版本标识，仅用于部署属性展示 */
    private static final String VERSION = "1.0.9";

    private static final List<String> SUPPORTED_PROFILES = Arrays.asList("dev", "test", "prod");

    /**
     * 已被平台同名实现替代的 jpower 自动配置：继续注册会造成双份 bean（ObjectMapper、事务属性源、
     * 请求日志过滤器等），这里统一从 spring.autoconfigure.exclude 里剔除，等 jpower 依赖删除后本清单可移除。
     */
    private static final List<String> EXCLUDED_JPOWER_AUTOCONFIGURATIONS = List.of(
            "top.jpower.core.boot.argument.SingleBodyConfig",
            "top.jpower.core.boot.config.JpowerJacksonConfig",
            "top.jpower.core.boot.config.XssConfig",
            "top.jpower.core.boot.config.TransactionConfig",
            "top.jpower.core.boot.config.AsyncSupportConfig",
            "top.jpower.core.log.config.LogConfig",
            "top.jpower.core.log.config.SkywalkingConfig",
            "top.jpower.core.log.config.RequestLogConfig"
    );

    private XfhjApplication() {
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
            properties.setProperty("xfhj.applicationName", appName);
            properties.setProperty("xfhj.hostName", Fc.toStr(localHost.getHostName(), "127.0.0.1"));
            properties.setProperty("xfhj.ip", Fc.toStr(localHost.getHostAddress(), "127.0.0.1"));
            properties.setProperty("xfhj.env", effectiveProfile);
            properties.setProperty("xfhj.version", VERSION);
            properties.setProperty("xfhj.mainPackages", source.getPackageName());

            SpringApplication application = builder.build();
            application.addListeners((ApplicationListener<org.springframework.boot.context.event.ApplicationEnvironmentPreparedEvent>) event -> {
                excludeJpowerAutoConfigurations(event);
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

    /** 把已被平台替代的 jpower 自动配置并入 spring.autoconfigure.exclude，保留用户已有排除项 */
    private static void excludeJpowerAutoConfigurations(
            org.springframework.boot.context.event.ApplicationEnvironmentPreparedEvent event) {
        List<String> excludes = new ArrayList<>(EXCLUDED_JPOWER_AUTOCONFIGURATIONS);
        String existing = event.getEnvironment().getProperty("spring.autoconfigure.exclude");
        if (StringUtils.hasText(existing)) {
            for (String item : existing.split(",")) {
                String trimmed = item.trim();
                if (!trimmed.isEmpty() && !excludes.contains(trimmed)) {
                    excludes.add(trimmed);
                }
            }
        }
        Map<String, Object> source = new LinkedHashMap<>();
        source.put("spring.autoconfigure.exclude", excludes);
        event.getEnvironment().getPropertySources()
                .addFirst(new MapPropertySource("xfhjExcludeJpowerAutoconfig", source));
    }
}
