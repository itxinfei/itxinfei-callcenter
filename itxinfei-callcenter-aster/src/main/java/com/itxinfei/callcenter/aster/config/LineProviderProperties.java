package com.itxinfei.callcenter.aster.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 线路供应商配置。
 * <p>
 * 没有真实线路时保持 {@code provider=mock}；接运营商 SIP 中继用 {@code sip-trunk}；
 * 接运营商 HTTP API 用 {@code api}，真实密钥通过环境变量或 Nacos 注入，不写进仓库。
 *
 * @author itxinfei
 */
@Data
@Component
@ConfigurationProperties(prefix = "itxinfei-callcenter.line")
public class LineProviderProperties {

    /**
     * 当前激活供应商标识，默认 mock，保证没有外线时不会误发真实呼叫。
     */
    private String provider = "mock";

    /**
     * 是否装配 mock 供应商；生产可以关掉，避免测试入口误用。
     */
    private Boolean mockEnabled = Boolean.TRUE;

    /**
     * 是否强制显式指定激活供应商；为 true 时 provider 为空即启动失败，禁止静默回落 mock。
     * <p>
     * 之所以不用 spring.profiles.active 判定：当前 Boot 实际仍以 dev profile 启动，prod profile 尚未切
     * （见《部署手册-中间件与数据》鉴权收口条目），按 profile 判断会让生产部署继续走兜底。
     * 与 {@code jpower.auth.dev-bypass} 同口径：显式开关，而非依赖 profile。
     */
    private Boolean providerRequired = Boolean.FALSE;

    private Mock mock = new Mock();

    private Api api = new Api();

    @Data
    public static class Mock {

        /**
         * 模拟检查耗时，仅用于让前端展示非零延迟，不会真的 sleep。
         */
        private Long latencyMs = 30L;

        /**
         * 模拟 DID 前缀。
         */
        private String didPrefix = "400";

        /**
         * 默认测试被叫号码。
         */
        private String testNumber = "13800138000";
    }

    @Data
    public static class Api {

        /**
         * 运营商 API 根地址，例如 https://carrier.example.com/openapi。
         */
        private String baseUrl;

        /**
         * 运营商分配的应用ID。
         */
        private String appId;

        /**
         * 运营商分配的应用密钥，只从环境变量/Nacos 注入。
         */
        private String appSecret;

        /**
         * 回调验签密钥，只从环境变量/Nacos 注入。
         */
        private String callbackSecret;

        /**
         * HTTP 超时，毫秒。
         */
        private Long timeoutMs = 5000L;

        /**
         * 供应商私有扩展参数，后续按真实契约解释。
         */
        private Map<String, Object> extras = new LinkedHashMap<>();
    }
}
