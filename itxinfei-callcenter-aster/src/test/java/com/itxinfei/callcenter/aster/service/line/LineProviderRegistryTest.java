package com.itxinfei.callcenter.aster.service.line;

import com.itxinfei.callcenter.aster.config.LineProviderProperties;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.EndpointsDao;
import com.itxinfei.callcenter.aster.dbs.dao.trunk.CallTrunkDao;
import com.itxinfei.callcenter.aster.service.line.api.ApiLineProvider;
import com.itxinfei.callcenter.aster.service.line.mock.MockLineProvider;
import com.itxinfei.callcenter.aster.service.line.sip.SipTrunkLineProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 供应商注册表测试：保证三个内置供应商装配后能按配置选中，配置写错时启动直接失败。
 *
 * @author itxinfei（心飞为你飞）
 */
@ExtendWith(MockitoExtension.class)
class LineProviderRegistryTest {

    @Mock
    private CallTrunkDao callTrunkDao;

    @Mock
    private EndpointsDao endpointsDao;

    @Test
    void mockIsActiveByDefaultAndAllBuiltinsAreVisible() {
        LineProviderProperties properties = new LineProviderProperties();
        LineProviderRegistry registry = registry(properties);

        assertEquals("mock", registry.active().descriptor().getCode());
        assertTrue(registry.codes().contains("mock"));
        assertTrue(registry.codes().contains("sip-trunk"));
        assertTrue(registry.codes().contains("api"));
        assertEquals(3, registry.catalog().size());
    }

    @Test
    void unknownConfiguredProviderFailsFast() {
        LineProviderProperties properties = new LineProviderProperties();
        properties.setProvider("not-exists");
        LineProviderRegistry registry = new LineProviderRegistry(
                List.of(new MockLineProvider(properties),
                        new SipTrunkLineProvider(callTrunkDao, endpointsDao),
                        new ApiLineProvider(properties)), properties);

        IllegalStateException exception = assertThrows(IllegalStateException.class, registry::init);
        assertTrue(exception.getMessage().contains("not-exists"));
    }

    private LineProviderRegistry registry(LineProviderProperties properties) {
        LineProviderRegistry registry = new LineProviderRegistry(
                List.of(new MockLineProvider(properties),
                        new SipTrunkLineProvider(callTrunkDao, endpointsDao),
                        new ApiLineProvider(properties)), properties);
        registry.init();
        return registry;
    }
}
