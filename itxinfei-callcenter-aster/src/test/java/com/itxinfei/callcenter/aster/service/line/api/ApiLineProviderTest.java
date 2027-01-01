package com.itxinfei.callcenter.aster.service.line.api;

import com.itxinfei.callcenter.aster.config.LineProviderProperties;
import com.itxinfei.callcenter.aster.service.line.model.LineDeprovisionCommand;
import com.itxinfei.callcenter.aster.service.line.model.LineProvisionResult;
import com.itxinfei.callcenter.aster.service.line.model.LineProviderTestCommand;
import com.itxinfei.callcenter.aster.service.line.model.LineProviderTestResult;
import com.itxinfei.callcenter.aster.service.line.model.LineUsageCommand;
import com.itxinfei.callcenter.aster.service.line.model.LineUsageResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 运营商 API 占位实现的契约测试：只能干跑，不能假装真实能力。
 *
 * @author itxinfei（心飞为你飞）
 */
class ApiLineProviderTest {

    private LineProviderProperties properties;
    private ApiLineProvider provider;

    @BeforeEach
    void setUp() {
        properties = new LineProviderProperties();
        properties.getApi().setBaseUrl("https://carrier.example.com/openapi");
        properties.getApi().setAppId("app-id");
        properties.getApi().setAppSecret("app-secret");
        provider = new ApiLineProvider(properties);
    }

    @Test
    void descriptorDoesNotClaimRealCapabilities() {
        assertEquals("api", provider.descriptor().getCode());
        assertFalse(provider.descriptor().isImplemented());
        assertFalse(provider.descriptor().getCapabilities().isNumberProvisioning());
        assertFalse(provider.descriptor().getCapabilities().isUsage());
    }

    @Test
    void testRejectsUnknownModeBeforeAnyExternalCall() {
        LineProviderTestResult result = provider.test(LineProviderTestCommand.builder()
                .mode("real-call")
                .dryRun(Boolean.TRUE)
                .build());

        assertFalse(result.isSuccess());
        assertTrue(result.getMessage().contains("connectivity"));
        assertEquals("real-call", result.getMode());
    }

    @Test
    void testDryRunPassesOnlyWhenConfigured() {
        LineProviderTestResult result = provider.test(LineProviderTestCommand.builder()
                .mode("connectivity")
                .dryRun(Boolean.TRUE)
                .build());

        assertTrue(result.isSuccess());
        assertTrue(result.isSimulated());
        assertTrue(result.getMessage().contains("未调用运营商"));
    }

    @Test
    void deprovisionRequiresConfiguration() {
        LineProviderProperties empty = new LineProviderProperties();
        ApiLineProvider unconfigured = new ApiLineProvider(empty);

        LineProvisionResult result = unconfigured.deprovision(LineDeprovisionCommand.builder()
                .providerRef("api-ref")
                .dryRun(Boolean.TRUE)
                .build());

        assertFalse(result.isSuccess());
        assertTrue(result.getMessage().contains("配置不完整"));
    }

    @Test
    void deprovisionRequiresProviderReferenceOrTrunk() {
        LineProvisionResult result = provider.deprovision(LineDeprovisionCommand.builder()
                .dryRun(Boolean.TRUE)
                .build());

        assertFalse(result.isSuccess());
        assertTrue(result.getMessage().contains("providerRef"));
    }

    @Test
    void deprovisionDryRunPassesWithProviderReference() {
        LineProvisionResult result = provider.deprovision(LineDeprovisionCommand.builder()
                .providerRef("api-ref")
                .dryRun(Boolean.TRUE)
                .build());

        assertTrue(result.isSuccess());
        assertTrue(result.isSimulated());
        assertEquals("api-ref", result.getProviderRef());
    }

    @Test
    void usageIsUnsupportedByPlaceholder() {
        LineUsageResult result = provider.usage(LineUsageCommand.builder()
                .dryRun(Boolean.TRUE)
                .build());

        assertFalse(result.isSuccess());
        assertTrue(result.getMessage().contains("未实现"));
    }
}
