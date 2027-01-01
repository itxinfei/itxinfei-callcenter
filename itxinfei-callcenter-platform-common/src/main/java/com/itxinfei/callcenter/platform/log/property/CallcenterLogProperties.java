package com.itxinfei.callcenter.platform.log.property;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 日志配置：对应 itxinfei-callcenter.log.*，驱动文件/ELK/Skywalking 输出与请求日志开关。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@ConfigurationProperties(prefix = "itxinfei-callcenter.log")
public class CallcenterLogProperties {

    /** 输出模式：file / elk / skywalking */
    private String mode;

    private Elk elk;

    private File file;

    private Skywalking skywalking;

    /**
     * 必须给默认实例：itxinfei-callcenter.log.request 未配置时 getRequest() 为 null，
     * RequestLoggingFilter 直接调用 isEnable() 会 NPE（每个请求 500）
     */
    private Request request = new Request();

    public static class Elk {
        private String destination;

        public String getDestination() {
            return destination;
        }

        public void setDestination(String destination) {
            this.destination = destination;
        }
    }

    @Data
    public static class File {
        private String info;
        private String base;
        private int historyDay;
        private String pattern;
    }

    public static class Skywalking {
        private String pattern;

        public String getPattern() {
            return pattern;
        }

        public void setPattern(String pattern) {
            this.pattern = pattern;
        }
    }

    @Data
    public static class Request {
        private boolean enable;
        private java.util.List<String> excludes;
    }
}
