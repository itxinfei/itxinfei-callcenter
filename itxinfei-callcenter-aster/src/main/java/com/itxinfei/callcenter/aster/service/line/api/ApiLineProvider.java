package com.itxinfei.callcenter.aster.service.line.api;

import com.itxinfei.callcenter.aster.config.LineProviderProperties;
import com.itxinfei.callcenter.aster.service.line.LineProvider;
import com.itxinfei.callcenter.aster.service.line.LineSupport;
import com.itxinfei.callcenter.aster.service.line.LineTestMode;
import com.itxinfei.callcenter.aster.service.line.model.LineDeprovisionCommand;
import com.itxinfei.callcenter.aster.service.line.model.LineProvisionCommand;
import com.itxinfei.callcenter.aster.service.line.model.LineProvisionResult;
import com.itxinfei.callcenter.aster.service.line.model.LineProviderCapabilities;
import com.itxinfei.callcenter.aster.service.line.model.LineProviderContext;
import com.itxinfei.callcenter.aster.service.line.model.LineProviderDescriptor;
import com.itxinfei.callcenter.aster.service.line.model.LineProviderStatus;
import com.itxinfei.callcenter.aster.service.line.model.LineProviderTestCommand;
import com.itxinfei.callcenter.aster.service.line.model.LineProviderTestResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.platform.util.Fc;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 运营商 HTTP API 适配器占位。
 * <p>
 * 真实签名、重试、限流、回调验签、异步开通任务都还没实现，所以 {@code implemented=false}。
 * 当前只做两件事：检查配置是否齐全、在 dryRun 模式下返回可预期的结果。真实合同没到位前
 * 绝不发外部请求。
 *
 * @author itxinfei（心飞为你飞）
 */
@Component
@RequiredArgsConstructor
public class ApiLineProvider implements LineProvider {

    private static final String CODE = "api";
    private static final String NAME = "运营商 API（预留）";
    private static final String CONFIG_MISSING = "API 配置不完整：需要 base-url、app-id、app-secret";

    private final LineProviderProperties properties;

    @Override
    public LineProviderDescriptor descriptor() {
        return LineProviderDescriptor.builder()
                .code(CODE)
                .name(NAME)
                .description("用于未来对接运营商/线路平台 HTTP API；当前只校验配置和干跑，不发真实请求")
                .testMode(false)
                .implemented(false)
                .capabilities(LineProviderCapabilities.builder()
                        .protocols(List.of("http-api", "sip"))
                        .inbound(false)
                        .outbound(false)
                        .did(false)
                        .numberProvisioning(false)
                        .numberRelease(false)
                        .realtimeStatus(false)
                        .cdr(false)
                        .recording(false)
                        .usage(false)
                        .build())
                .build();
    }

    @Override
    public LineProviderStatus status(LineProviderContext context) {
        Map<String, Object> details = new LinkedHashMap<>();
        LineProviderProperties.Api api = properties.getApi();
        details.put("baseUrl", api == null ? null : api.getBaseUrl());
        details.put("appId", mask(api == null ? null : api.getAppId()));
        details.put("timeoutMs", api == null ? null : api.getTimeoutMs());
        details.put("implemented", false);
        details.put("note", "真实签名、重试、回调和异步开通尚未实现");
        return LineProviderStatus.builder()
                .provider(CODE)
                .providerName(NAME)
                .configured(configured())
                .healthy(false)
                .message(configured()
                        ? "API 配置已齐全，但适配器尚未实现；当前只能干跑"
                        : CONFIG_MISSING)
                .checkedAt(LocalDateTime.now())
                .latencyMs(0L)
                .details(details)
                .build();
    }

    @Override
    public LineProviderTestResult test(LineProviderTestCommand command) {
        String mode = LineTestMode.normalize(command == null ? null : command.getMode());
        if (!LineTestMode.supports(mode)) {
            return LineProviderTestResult.failure(CODE, mode, LineTestMode.UNSUPPORTED_MESSAGE);
        }
        if (!configured()) {
            return LineProviderTestResult.failure(CODE, mode, CONFIG_MISSING);
        }
        if (!LineSupport.dryRun(command == null ? null : command.getDryRun())) {
            return LineProviderTestResult.failure(CODE, mode,
                    "真实 API 调用尚未实现；当前只允许 dryRun=true");
        }
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("baseUrl", properties.getApi().getBaseUrl());
        details.put("dryRun", true);
        details.put("implemented", false);
        return LineProviderTestResult.simulatedSuccess(CODE, mode, 0L,
                "API 干跑通过：配置齐全，未调用运营商接口", details);
    }

    @Override
    public LineProvisionResult provision(LineProvisionCommand command) {
        if (!configured()) {
            return LineProvisionResult.unsupported(CODE, CONFIG_MISSING);
        }
        if (!LineSupport.dryRun(command == null ? null : command.getDryRun())) {
            return LineProvisionResult.unsupported(CODE, "真实开通尚未实现；当前只允许 dryRun=true");
        }
        String lineNumber = command == null ? null : LineSupport.trimToNull(command.getLineNumber());
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("dryRun", true);
        details.put("implemented", false);
        details.put("note", "没有调用运营商接口，也没有落库");
        return LineProvisionResult.builder()
                .provider(CODE)
                .success(true)
                .simulated(true)
                .providerRef("api-dryrun-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8))
                .dids(lineNumber == null ? List.of() : List.of(lineNumber))
                .message("API 开通干跑通过；真实开通接口尚未实现")
                .details(details)
                .build();
    }

    @Override
    public LineProvisionResult deprovision(LineDeprovisionCommand command) {
        if (!configured()) {
            return LineProvisionResult.unsupported(CODE, CONFIG_MISSING);
        }
        String providerRef = command == null ? null : LineSupport.trimToNull(command.getProviderRef());
        if (providerRef == null && (command == null || command.getTrunkId() == null)) {
            return LineProvisionResult.unsupported(CODE, "回收必须提供 providerRef 或 trunkId");
        }
        if (!LineSupport.dryRun(command == null ? null : command.getDryRun())) {
            return LineProvisionResult.unsupported(CODE, "真实回收尚未实现；当前只允许 dryRun=true");
        }
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("dryRun", true);
        details.put("implemented", false);
        return LineProvisionResult.builder()
                .provider(CODE)
                .success(true)
                .simulated(true)
                .providerRef(providerRef)
                .message("API 回收干跑通过；真实回收接口尚未实现")
                .details(details)
                .build();
    }

    private boolean configured() {
        LineProviderProperties.Api api = properties.getApi();
        return api != null && Fc.isNotBlank(api.getBaseUrl()) && Fc.isNotBlank(api.getAppId())
                && Fc.isNotBlank(api.getAppSecret());
    }

    private String mask(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        if (value.length() <= 4) {
            return "****";
        }
        return value.substring(0, 2) + "****" + value.substring(value.length() - 2);
    }
}
