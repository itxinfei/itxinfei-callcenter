package com.qidiangk.xfhj.aster.service.line.mock;

import com.qidiangk.xfhj.aster.config.LineProviderProperties;
import com.qidiangk.xfhj.aster.service.line.LineProvider;
import com.qidiangk.xfhj.aster.service.line.model.LineDeprovisionCommand;
import com.qidiangk.xfhj.aster.service.line.model.LineNumberCommand;
import com.qidiangk.xfhj.aster.service.line.model.LineNumberInfo;
import com.qidiangk.xfhj.aster.service.line.model.LineNumberResult;
import com.qidiangk.xfhj.aster.service.line.model.LineProvisionCommand;
import com.qidiangk.xfhj.aster.service.line.model.LineProvisionResult;
import com.qidiangk.xfhj.aster.service.line.model.LineProviderCapabilities;
import com.qidiangk.xfhj.aster.service.line.model.LineProviderContext;
import com.qidiangk.xfhj.aster.service.line.model.LineProviderDescriptor;
import com.qidiangk.xfhj.aster.service.line.model.LineProviderStatus;
import com.qidiangk.xfhj.aster.service.line.model.LineProviderTestCommand;
import com.qidiangk.xfhj.aster.service.line.model.LineProviderTestResult;
import com.qidiangk.xfhj.aster.service.line.model.LineUsageCommand;
import com.qidiangk.xfhj.aster.service.line.model.LineUsageResult;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 无真实线路时的测试替身。
 * <p>
 * 只做三件事：返回可预期的状态、校验接口入参、返回模拟开通引用。不会发起真实外呼、
 * 不会写 Asterisk、不会调用任何运营商接口，也不会产生真实计费。
 *
 * @author 心飞
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "xfhj.line", name = "mock-enabled", havingValue = "true", matchIfMissing = true)
public class MockLineProvider implements LineProvider {

    private static final Set<String> MODES = Set.of("connectivity", "inbound", "outbound");
    private static final String PHONE_PATTERN = "^[0-9*#+]{2,32}$";

    private final LineProviderProperties properties;

    @Override
    public LineProviderDescriptor descriptor() {
        return LineProviderDescriptor.builder()
                .code("mock")
                .name("Mock 测试线路")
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
        details.put("mode", "mock");
        details.put("realLine", false);
        details.put("didPrefix", mock == null ? null : mock.getDidPrefix());
        details.put("testNumber", mock == null ? null : mock.getTestNumber());
        details.put("tenantCode", context == null ? null : context.getTenantCode());
        return LineProviderStatus.builder()
                .provider("mock")
                .providerName("Mock 测试线路")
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
        String mode = normalizeMode(command == null ? null : command.getMode());
        if (!MODES.contains(mode)) {
            return fail(mode, "测试类型只支持 connectivity、inbound、outbound");
        }
        long latency = latencyMs();
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("dryRun", command == null || Boolean.TRUE.equals(command.getDryRun()));
        details.put("tenantCode", command == null ? null : command.getTenantCode());

        if ("outbound".equals(mode)) {
            String phone = trimToNull(command == null ? null : command.getPhone());
            if (phone == null) {
                phone = properties.getMock() == null ? "13800138000" : properties.getMock().getTestNumber();
            }
            if (phone == null || !phone.matches(PHONE_PATTERN)) {
                return fail(mode, "测试被叫号码格式不正确，只允许数字、*、#、+，长度 2-32");
            }
            details.put("phone", phone);
            return success(mode, latency, "Mock 外呼测试通过；未向运营商发起真实呼叫", details);
        }

        if ("inbound".equals(mode)) {
            String did = trimToNull(command == null ? null : command.getDid());
            if (did == null) {
                String prefix = properties.getMock() == null ? "400" : properties.getMock().getDidPrefix();
                did = (prefix == null ? "400" : prefix) + "000000";
            }
            if (!did.matches(PHONE_PATTERN)) {
                return fail(mode, "测试 DID 格式不正确，只允许数字、*、#、+，长度 2-32");
            }
            details.put("did", did);
            return success(mode, latency, "Mock 呼入测试通过；未触发真实 DID 呼入", details);
        }

        return success(mode, latency, "Mock 连通性检查通过；没有真实线路可校验", details);
    }

    @Override
    public LineProvisionResult provision(LineProvisionCommand command) {
        String lineNumber = command == null ? null : trimToNull(command.getLineNumber());
        if (lineNumber != null && !lineNumber.matches(PHONE_PATTERN)) {
            return LineProvisionResult.unsupported("mock",
                    "开通号码格式不正确，只允许数字、*、#、+，长度 2-32");
        }
        String providerRef = "mock-" + (command == null || command.getTrunkId() == null
                ? "na" : command.getTrunkId()) + "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        String endpoint = command == null || command.getTrunkId() == null
                ? "trunk_mock" : "trunk_mock_" + command.getTrunkId();
        if (lineNumber == null) {
            String prefix = properties.getMock() == null ? "400" : properties.getMock().getDidPrefix();
            lineNumber = (prefix == null ? "400" : prefix) + "000000";
        }
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("dryRun", command == null || Boolean.TRUE.equals(command.getDryRun()));
        details.put("note", "Mock 开通不会落库，也不会写 Asterisk");
        return LineProvisionResult.builder()
                .provider("mock")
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
        details.put("dryRun", command == null || Boolean.TRUE.equals(command.getDryRun()));
        details.put("note", "Mock 回收不会调用任何外部接口");
        return LineProvisionResult.builder()
                .provider("mock")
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
        String number = command == null ? null : trimToNull(command.getNumber());
        if (number == null) {
            number = numberPrefix() + "000001";
        }
        if (!number.matches(PHONE_PATTERN)) {
            return numberFail(number, "号码格式不正确，只允许数字、*、#、+，长度 2-32");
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
        details.put("dryRun", command == null || Boolean.TRUE.equals(command.getDryRun()));
        details.put("note", "Mock 预留不会落库，也不会调用运营商");
        return LineNumberResult.builder()
                .provider("mock")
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
        String number = command == null ? null : trimToNull(command.getNumber());
        String providerRef = command == null ? null : trimToNull(command.getProviderRef());
        if (number == null && providerRef == null) {
            return numberFail(null, "号码和供应商引用ID至少传一个");
        }
        if (number != null && !number.matches(PHONE_PATTERN)) {
            return numberFail(number, "号码格式不正确，只允许数字、*、#、+，长度 2-32");
        }
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("dryRun", command == null || Boolean.TRUE.equals(command.getDryRun()));
        details.put("note", "Mock 释放不会调用运营商，也不会改本地 DID");
        return LineNumberResult.builder()
                .provider("mock")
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
                    .provider("mock")
                    .success(false)
                    .simulated(true)
                    .message("结束时间必须晚于开始时间")
                    .build();
        }
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("dryRun", command == null || Boolean.TRUE.equals(command.getDryRun()));
        details.put("beginTime", command == null ? null : command.getBeginTime());
        details.put("endTime", command == null ? null : command.getEndTime());
        details.put("note", "Mock 用量是固定模拟数据，不是真实话单");
        return LineUsageResult.builder()
                .provider("mock")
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
                .provider("mock")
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
                .provider("mock")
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

    private LineProviderTestResult success(String mode, long latency, String message,
                                           Map<String, Object> details) {
        return LineProviderTestResult.builder()
                .provider("mock")
                .mode(mode)
                .success(true)
                .simulated(true)
                .latencyMs(latency)
                .message(message)
                .details(details)
                .build();
    }

    private LineProviderTestResult fail(String mode, String message) {
        return LineProviderTestResult.builder()
                .provider("mock")
                .mode(mode)
                .success(false)
                .simulated(true)
                .latencyMs(0L)
                .message(message)
                .build();
    }

    private long latencyMs() {
        if (properties.getMock() == null || properties.getMock().getLatencyMs() == null) {
            return 0L;
        }
        return Math.max(0L, properties.getMock().getLatencyMs());
    }

    private String normalizeMode(String mode) {
        return mode == null || mode.isBlank() ? "connectivity" : mode.trim().toLowerCase();
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
