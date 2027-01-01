package com.itxinfei.callcenter.aster.service.line.mock;

import com.itxinfei.callcenter.aster.config.LineProviderProperties;
import com.itxinfei.callcenter.aster.constants.TrunkEndpoint;
import com.itxinfei.callcenter.aster.service.line.model.LineDeprovisionCommand;
import com.itxinfei.callcenter.aster.service.line.model.LineNumberCommand;
import com.itxinfei.callcenter.aster.service.line.model.LineNumberInfo;
import com.itxinfei.callcenter.aster.service.line.model.LineNumberResult;
import com.itxinfei.callcenter.aster.service.line.model.LineProvisionCommand;
import com.itxinfei.callcenter.aster.service.line.model.LineProvisionResult;
import com.itxinfei.callcenter.aster.service.line.model.LineProviderContext;
import com.itxinfei.callcenter.aster.service.line.model.LineProviderStatus;
import com.itxinfei.callcenter.aster.service.line.model.LineProviderTestCommand;
import com.itxinfei.callcenter.aster.service.line.model.LineProviderTestResult;
import com.itxinfei.callcenter.aster.service.line.model.LineUsageCommand;
import com.itxinfei.callcenter.aster.service.line.model.LineUsageResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Mock 线路供应商的契约测试：验证无真实线路时唯一允许的行为。
 *
 * @author itxinfei（心飞为你飞）
 */
class MockLineProviderTest {

    private MockLineProvider provider;

    @BeforeEach
    void setUp() {
        LineProviderProperties properties = new LineProviderProperties();
        properties.getMock().setLatencyMs(12L);
        properties.getMock().setDidPrefix("400");
        properties.getMock().setTestNumber("13800138000");
        provider = new MockLineProvider(properties);
    }

    @Test
    void descriptorIsMockAndImplemented() {
        assertEquals("mock", provider.descriptor().getCode());
        assertTrue(provider.descriptor().isTestMode());
        assertTrue(provider.descriptor().isImplemented());
        assertTrue(provider.descriptor().getCapabilities().isOutbound());
        assertFalse(provider.descriptor().getCapabilities().isRecording());
    }

    @Test
    void statusNeverClaimsRealLine() {
        LineProviderStatus status = provider.status(LineProviderContext.builder()
                .tenantCode("000000")
                .build());

        assertEquals("mock", status.getProvider());
        assertTrue(status.isConfigured());
        assertTrue(status.isHealthy());
        assertEquals(12L, status.getLatencyMs());
        assertEquals(false, status.getDetails().get("realLine"));
        assertTrue(status.getMessage().contains("不会产生真实通话"));
    }

    @Test
    void outboundTestReturnsSimulatedResultWithRequestedPhone() {
        LineProviderTestResult result = provider.test(LineProviderTestCommand.builder()
                .mode("outbound")
                .phone("13912345678")
                .dryRun(Boolean.TRUE)
                .build());

        assertTrue(result.isSuccess());
        assertTrue(result.isSimulated());
        assertEquals("outbound", result.getMode());
        assertEquals("13912345678", result.getDetails().get("phone"));
        assertEquals(12L, result.getLatencyMs());
    }

    @Test
    void inboundTestUsesConfiguredDidWhenNoneProvided() {
        LineProviderTestResult result = provider.test(LineProviderTestCommand.builder()
                .mode("inbound")
                .dryRun(Boolean.TRUE)
                .build());

        assertTrue(result.isSuccess());
        assertEquals("400000000", result.getDetails().get("did"));
    }

    @Test
    void unknownModeIsRejected() {
        LineProviderTestResult result = provider.test(LineProviderTestCommand.builder()
                .mode("real-call")
                .build());

        assertFalse(result.isSuccess());
        assertTrue(result.getMessage().contains("connectivity"));
    }

    @Test
    void provisionReturnsMockReferenceAndNeverRealEndpoint() {
        LineProvisionResult result = provider.provision(LineProvisionCommand.builder()
                .trunkId(7L)
                .lineNumber("02188886666")
                .dryRun(Boolean.TRUE)
                .build());

        assertTrue(result.isSuccess());
        assertTrue(result.isSimulated());
        assertEquals("trunk_7", result.getEndpoint());
        assertTrue(TrunkEndpoint.isValid(result.getEndpoint()));
        assertEquals("02188886666", result.getDids().get(0));
        assertNotNull(result.getProviderRef());
        assertTrue(result.getProviderRef().startsWith("mock-7-"));
        assertEquals(true, result.getDetails().get("dryRun"));
    }

    @Test
    void provisionWithoutTrunkIdReturnsNoEndpoint() {
        LineProvisionResult result = provider.provision(LineProvisionCommand.builder()
                .dryRun(Boolean.TRUE)
                .build());

        assertTrue(result.isSuccess());
        assertNull(result.getEndpoint());
        assertTrue(result.getProviderRef().startsWith("mock-na-"));
    }

    @Test
    void deprovisionIsIdempotentAndSimulated() {
        LineProvisionResult result = provider.deprovision(LineDeprovisionCommand.builder()
                .providerRef("mock-7-abc")
                .dryRun(Boolean.TRUE)
                .build());

        assertTrue(result.isSuccess());
        assertTrue(result.isSimulated());
        assertEquals("mock-7-abc", result.getProviderRef());
        assertEquals("mock", result.getProvider());
    }

    @Test
    void listsDeterministicMockNumbersWithStatuses() {
        List<LineNumberInfo> numbers = provider.listNumbers(LineProviderContext.builder()
                .tenantCode("000000")
                .build());

        assertEquals(3, numbers.size());
        assertEquals("400000001", numbers.get(0).getNumber());
        assertEquals("AVAILABLE", numbers.get(0).getStatus());
        assertEquals("RESERVED", numbers.get(1).getStatus());
        assertEquals("IN_USE", numbers.get(2).getStatus());
        assertTrue(numbers.get(0).isSimulated());
        assertEquals(5000L, numbers.get(0).getMonthlyFeeFen());
        assertEquals("mock-num-1", numbers.get(0).getProviderRef());
    }

    @Test
    void reserveReturnsMockNumberAndProviderReference() {
        LineNumberResult result = provider.reserveNumber(LineNumberCommand.builder()
                .dryRun(Boolean.TRUE)
                .build());

        assertTrue(result.isSuccess());
        assertTrue(result.isSimulated());
        assertEquals("400000001", result.getNumber());
        assertEquals("RESERVED", result.getStatus());
        assertNotNull(result.getProviderRef());
        assertTrue(result.getProviderRef().startsWith("mock-num-"));
        assertEquals(true, result.getDetails().get("dryRun"));
    }

    @Test
    void releaseRequiresNumberOrProviderReference() {
        LineNumberResult empty = provider.releaseNumber(LineNumberCommand.builder()
                .dryRun(Boolean.TRUE)
                .build());
        assertFalse(empty.isSuccess());
        assertTrue(empty.getMessage().contains("至少传一个"));

        LineNumberResult released = provider.releaseNumber(LineNumberCommand.builder()
                .providerRef("mock-num-abc")
                .dryRun(Boolean.TRUE)
                .build());
        assertTrue(released.isSuccess());
        assertTrue(released.isSimulated());
        assertEquals("AVAILABLE", released.getStatus());
        assertEquals("mock-num-abc", released.getProviderRef());
    }

    @Test
    void reserveRejectsKnownOccupiedNumber() {
        LineNumberResult result = provider.reserveNumber(LineNumberCommand.builder()
                .number("400000002")
                .dryRun(Boolean.TRUE)
                .build());

        assertFalse(result.isSuccess());
        assertTrue(result.getMessage().contains("RESERVED"));
        assertEquals("400000002", result.getNumber());
    }

    @Test
    void releaseRejectsInvalidNumber() {
        LineNumberResult result = provider.releaseNumber(LineNumberCommand.builder()
                .number("not-a-number")
                .dryRun(Boolean.TRUE)
                .build());

        assertFalse(result.isSuccess());
        assertTrue(result.getMessage().contains("格式不正确"));
    }

    @Test
    void provisionRejectsInvalidLineNumber() {
        LineProvisionResult result = provider.provision(LineProvisionCommand.builder()
                .trunkId(7L)
                .lineNumber("bad number!")
                .dryRun(Boolean.TRUE)
                .build());

        assertFalse(result.isSuccess());
        assertTrue(result.getMessage().contains("格式不正确"));
    }

    @Test
    void usageReturnsSimulatedSummaryAndNeverRealBilling() {
        LineUsageResult result = provider.usage(LineUsageCommand.builder()
                .beginTime(LocalDateTime.of(2026, 11, 1, 0, 0))
                .endTime(LocalDateTime.of(2026, 12, 1, 0, 0))
                .dryRun(Boolean.TRUE)
                .build());

        assertTrue(result.isSuccess());
        assertTrue(result.isSimulated());
        assertEquals(2L, result.getTotalCalls());
        assertEquals(1L, result.getConnectedCalls());
        assertEquals(65L, result.getTotalDurationSeconds());
        assertEquals(130L, result.getTotalFeeFen());
        assertEquals("CNY", result.getCurrency());
        assertTrue(result.getMessage().contains("不代表真实计费"));
    }

    @Test
    void usageRejectsInvalidTimeRange() {
        LineUsageResult result = provider.usage(LineUsageCommand.builder()
                .beginTime(LocalDateTime.of(2026, 12, 1, 0, 0))
                .endTime(LocalDateTime.of(2026, 11, 1, 0, 0))
                .dryRun(Boolean.TRUE)
                .build());

        assertFalse(result.isSuccess());
        assertTrue(result.getMessage().contains("晚于开始时间"));
    }
}
