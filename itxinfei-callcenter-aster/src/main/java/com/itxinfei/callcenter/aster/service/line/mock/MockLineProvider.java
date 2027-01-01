package com.itxinfei.callcenter.aster.service.line.mock;

import com.itxinfei.callcenter.aster.config.LineProviderProperties;
import com.itxinfei.callcenter.aster.constants.TrunkEndpoint;
import com.itxinfei.callcenter.aster.service.line.LineProvider;
import com.itxinfei.callcenter.aster.service.line.LineSupport;
import com.itxinfei.callcenter.aster.service.line.LineTestMode;
import com.itxinfei.callcenter.aster.utils.NumberRules;
import com.itxinfei.callcenter.aster.service.line.model.LineDeprovisionCommand;
import com.itxinfei.callcenter.aster.service.line.model.LineNumberCommand;
import com.itxinfei.callcenter.aster.service.line.model.LineNumberInfo;
import com.itxinfei.callcenter.aster.service.line.model.LineNumberResult;
import com.itxinfei.callcenter.aster.service.line.model.LineProvisionCommand;
import com.itxinfei.callcenter.aster.service.line.model.LineProvisionResult;
import com.itxinfei.callcenter.aster.service.line.model.LineProviderCapabilities;
import com.itxinfei.callcenter.aster.service.line.model.LineProviderContext;
import com.itxinfei.callcenter.aster.service.line.model.LineProviderDescriptor;
import com.itxinfei.callcenter.aster.service.line.model.LineProviderStatus;
import com.itxinfei.callcenter.aster.service.line.model.LineProviderTestCommand;
import com.itxinfei.callcenter.aster.service.line.model.LineProviderTestResult;
import com.itxinfei.callcenter.aster.service.line.model.LineUsageCommand;
import com.itxinfei.callcenter.aster.service.line.model.LineUsageResult;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 无真实线路时的测试替身。
 * <p>
 * 只做三件事：返回可预期的状态、校验接口入参、返回模拟开通引用。不会发起真实外呼、
 * 不会写 Asterisk、不会调用任何运营商接口，也不会产生真实计费。
 *
 * @author itxinfei（心飞为你飞）
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "itxinfei-callcenter.line", name = "mock-enabled", havingValue = "true", matchIfMissing = true)
public class MockLineProvider implements LineProvider {

    private static final String CODE = "mock";
    private static final String NAME = "Mock 测试线路";

    private final LineProviderProperties properties;

    @Override
    public LineProviderDescriptor descriptor() {
        return LineProviderDescriptor.builder()
                .code(CODE)
                .name(NAME)
                .description("没有真实运营商线路时使用；不发起真实呼叫、不写运营商数据、不产生真实计费")
                .testMode(true)
                .implemented(true)
                .capabilities(LineProviderCapabilities.builder()
                        .protocols(List.of("mock"))
                        .inbound(true)
                        .outbound(true)
                        .did(true)
                        .numberProvisioning(true)
                        .numberRelease(true)
                        .realtimeStatus(true)
                        .cdr(false)
                        .recording(false)
                        .usage(true)
                        .build())
                .build();
    }

    @Override
    public LineProviderStatus status(LineProviderContext context) {
        LineProviderProperties.Mock mock = properties.getMock();
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("mode", CODE);
        details.put("realLine", false);
        details.put("didPrefix", mock == null ? null : mock.getDidPrefix());
        details.put("testNumber", mock == null ? null : mock.getTestNumber());
        details.put("tenantCode", context == null ? null : context.getTenantCode());
        return LineProviderStatus.builder()
                .provider(CODE)
                .providerName(NAME)
                .configured(true)
                .healthy(true)
                .message("Mock 线路可用；所有结果均为模拟，不会产生真实通话")
                .checkedAt(LocalDateTime.now())
                .latencyMs(latencyMs())
                .details(details)
                .build();
    }

    @Override
    public LineProviderTestResult test(LineProviderTestCommand command) {
        String mode = LineTestMode.normalize(command == null ? null : command.getMode());
        if (!LineTestMode.supports(mode)) {
            return LineProviderTestResult.failure(CODE, mode, LineTestMode.UNSUPPORTED_MESSAGE);
        }
        long latency = latencyMs();
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("dryRun", LineSupport.dryRun(command == null ? null : command.getDryRun()));
        details.put("tenantCode", command == null ? null : command.getTenantCode());

        if (LineTestMode.OUTBOUND.equals(mode)) {
            String phone = LineSupport.trimToNull(command == null ? null : command.getPhone());
            if (phone == null) {
                phone = properties.getMock() == null ? null : properties.getMock().getTestNumber();
            }
            if (!NumberRules.isDialable(phone)) {
                return LineProviderTestResult.failure(CODE, mode,
                        "测试被叫号码格式不正确，" + NumberRules.DIAL_RULE);
            }
            details.put("phone", phone);
            return LineProviderTestResult.simulatedSuccess(CODE, mode, latency,
                    "Mock 外呼测试通过；未向运营商发起真实呼叫", details);
        }

        if (LineTestMode.INBOUND.equals(mode)) {
            String did = LineSupport.trimToNull(command == null ? null : command.getDid());
            if (did == null) {
                did = numberPrefix() + "000000";
            }
            if (!NumberRules.isDialable(did)) {
                return LineProviderTestResult.failure(CODE, mode,
                        "测试 DID 格式不正确，" + NumberRules.DIAL_RULE);
            }
            details.put("did", did);
            return LineProviderTestResult.simulatedSuccess(CODE, mode, latency,
                    "Mock 呼入测试通过；未触发真实 DID 呼入", details);
        }

        return LineProviderTestResult.simulatedSuccess(CODE, mode, latency,
                "Mock 连通性检查通过；没有真实线路可校验", details);
    }

    @Override
    public LineProvisionResult provision(LineProvisionCommand command) {
        String lineNumber = command == null ? null : LineSupport.trimToNull(command.getLineNumber());
        if (lineNumber != null && !NumberRules.isDialable(lineNumber)) {
            return LineProvisionResult.unsupported(CODE,
                    "开通号码格式不正确，" + NumberRules.DIAL_RULE);
        }
        Long trunkId = command == null ? null : command.getTrunkId();
        String providerRef = "mock-" + (trunkId == null ? "na" : trunkId) + "-"
                + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        String endpoint = TrunkEndpoint.of(trunkId);
        if (lineNumber == null) {
            lineNumber = numberPrefix() + "000000";
        }
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("dryRun", LineSupport.dryRun(command == null ? null : command.getDryRun()));
        details.put("note", "Mock 开通不会落库，也不会写 Asterisk");
        return LineProvisionResult.builder()
                .provider(CODE)
                .success(true)
                .simulated(true)
                .providerRef(providerRef)
                .endpoint(endpoint)
                .dids(List.of(lineNumber))
                .message("Mock 开通完成；只返回模拟引用，未落库、未写 Asterisk")
                .details(details)
                .build();
    }

    @Override
    public LineProvisionResult deprovision(LineDeprovisionCommand command) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("dryRun", LineSupport.dryRun(command == null ? null : command.getDryRun()));
        details.put("note", "Mock 回收不会调用任何外部接口");
        return LineProvisionResult.builder()
                .provider(CODE)
                .success(true)
                .simulated(true)
                .providerRef(command == null ? null : command.getProviderRef())
                .message("Mock 回收完成；没有调用外部接口")
                .details(details)
                .build();
    }

    @Override
    public List<LineNumberInfo> listNumbers(LineProviderContext context) {
        String prefix = numberPrefix();
        return List.of(
                number(prefix + "000001", "mock-num-1", "AVAILABLE"),
                number(prefix + "000002", "mock-num-2", "RESERVED"),
                number(prefix + "000003", "mock-num-3", "IN_USE"));
    }

    @Override
    public LineNumberResult reserveNumber(LineNumberCommand command) {
        String number = command == null ? null : LineSupport.trimToNull(command.getNumber());
        if (number == null) {
            number = numberPrefix() + "000001";
        }
        if (!NumberRules.isDialable(number)) {
            return numberFail(number, "号码格式不正确，" + NumberRules.DIAL_RULE);
        }
        String numberToCheck = number;
        String knownStatus = listNumbers(null).stream()
                .filter(item -> numberToCheck.equals(item.getNumber()))
                .map(LineNumberInfo::getStatus)
                .findFirst()
                .orElse(null);
        if (knownStatus != null && !"AVAILABLE".equals(knownStatus)) {
            return numberFail(number, "号码当前状态为 " + knownStatus + "，不能预留");
        }
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("dryRun", LineSupport.dryRun(command == null ? null : command.getDryRun()));
        details.put("note", "Mock 预留不会落库，也不会调用运营商");
        return LineNumberResult.builder()
                .provider(CODE)
                .success(true)
                .simulated(true)
                .number(number)
                .providerRef("mock-num-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8))
                .status("RESERVED")
                .message("Mock 号码预留完成；没有占用真实号码")
                .details(details)
                .build();
    }

    @Override
    public LineNumberResult releaseNumber(LineNumberCommand command) {
        String number = command == null ? null : LineSupport.trimToNull(command.getNumber());
        String providerRef = command == null ? null : LineSupport.trimToNull(command.getProviderRef());
        if (number == null && providerRef == null) {
            return numberFail(null, "号码和供应商引用ID至少传一个");
        }
        if (number != null && !NumberRules.isDialable(number)) {
            return numberFail(number, "号码格式不正确，" + NumberRules.DIAL_RULE);
        }
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("dryRun", LineSupport.dryRun(command == null ? null : command.getDryRun()));
        details.put("note", "Mock 释放不会调用运营商，也不会改本地 DID");
        return LineNumberResult.builder()
                .provider(CODE)
                .success(true)
                .simulated(true)
                .number(number)
                .providerRef(providerRef)
                .status("AVAILABLE")
                .message("Mock 号码释放完成；没有释放真实号码")
                .details(details)
                .build();
    }

    @Override
    public LineUsageResult usage(LineUsageCommand command) {
        if (command != null && command.getBeginTime() != null && command.getEndTime() != null
                && !command.getEndTime().isAfter(command.getBeginTime())) {
            return LineUsageResult.builder()
                    .provider(CODE)
                    .success(false)
                    .simulated(true)
                    .message("结束时间必须晚于开始时间")
                    .build();
        }
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("dryRun", LineSupport.dryRun(command == null ? null : command.getDryRun()));
        details.put("beginTime", command == null ? null : command.getBeginTime());
        details.put("endTime", command == null ? null : command.getEndTime());
        details.put("note", "Mock 用量是固定模拟数据，不是真实话单");
        return LineUsageResult.builder()
                .provider(CODE)
                .success(true)
                .simulated(true)
                .totalCalls(2L)
                .connectedCalls(1L)
                .totalDurationSeconds(65L)
                .totalFeeFen(130L)
                .currency("CNY")
                .message("Mock 用量查询完成；返回固定模拟数据，不代表真实计费")
                .details(details)
                .build();
    }

    private LineNumberInfo number(String number, String providerRef, String status) {
        return LineNumberInfo.builder()
                .provider(CODE)
                .number(number)
                .providerRef(providerRef)
                .status(status)
                .numberType("DID")
                .region("本地")
                .monthlyFeeFen(5000L)
                .simulated(true)
                .attributes(Map.of("mock", true))
                .build();
    }

    private LineNumberResult numberFail(String number, String message) {
        return LineNumberResult.builder()
                .provider(CODE)
                .success(false)
                .simulated(true)
                .number(number)
                .message(message)
                .build();
    }

    private String numberPrefix() {
        String prefix = properties.getMock() == null ? null : properties.getMock().getDidPrefix();
        return prefix == null || prefix.isBlank() ? "400" : prefix.trim();
    }

    private long latencyMs() {
        if (properties.getMock() == null || properties.getMock().getLatencyMs() == null) {
            return 0L;
        }
        return Math.max(0L, properties.getMock().getLatencyMs());
    }
}
