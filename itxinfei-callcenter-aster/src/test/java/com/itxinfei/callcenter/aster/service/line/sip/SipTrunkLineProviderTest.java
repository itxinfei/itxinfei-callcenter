package com.itxinfei.callcenter.aster.service.line.sip;

import com.itxinfei.callcenter.aster.dbs.dao.asterisk.EndpointsDao;
import com.itxinfei.callcenter.aster.dbs.dao.trunk.CallTrunkDao;
import com.itxinfei.callcenter.aster.dbs.entity.trunk.CallTrunkDO;
import com.itxinfei.callcenter.aster.service.line.model.LineProviderTestCommand;
import com.itxinfei.callcenter.aster.service.line.model.LineProviderTestResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * SIP 中继适配器的边界测试：不支持的测试类型和未启用中继必须直接失败。
 *
 * @author itxinfei（心飞为你飞）
 */
class SipTrunkLineProviderTest {

    private CallTrunkDao callTrunkDao;
    private EndpointsDao endpointsDao;
    private SipTrunkLineProvider provider;

    @BeforeEach
    void setUp() {
        callTrunkDao = mock(CallTrunkDao.class);
        endpointsDao = mock(EndpointsDao.class);
        provider = new SipTrunkLineProvider(callTrunkDao, endpointsDao);
    }

    @Test
    void unknownModeIsRejectedWithoutTouchingDatabase() {
        LineProviderTestResult result = provider.test(LineProviderTestCommand.builder()
                .mode("real-call")
                .trunkId(1L)
                .dryRun(Boolean.FALSE)
                .build());

        assertFalse(result.isSuccess());
        assertTrue(result.getMessage().contains("connectivity"));
        verifyNoInteractions(callTrunkDao, endpointsDao);
    }

    @Test
    void disabledTrunkIsRejectedBeforeEndpointCheck() {
        CallTrunkDO trunk = new CallTrunkDO();
        trunk.setId(9L);
        trunk.setEnabled(Boolean.FALSE);
        when(callTrunkDao.getById(9L)).thenReturn(trunk);

        LineProviderTestResult result = provider.test(LineProviderTestCommand.builder()
                .mode("connectivity")
                .trunkId(9L)
                .dryRun(Boolean.TRUE)
                .build());

        assertFalse(result.isSuccess());
        assertTrue(result.getMessage().contains("未启用"));
        verifyNoInteractions(endpointsDao);
    }
}
