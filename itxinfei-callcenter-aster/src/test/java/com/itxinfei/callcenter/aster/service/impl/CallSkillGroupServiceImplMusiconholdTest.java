package com.itxinfei.callcenter.aster.service.impl;

import com.itxinfei.callcenter.aster.dbs.dao.route.CallRouteDao;
import com.itxinfei.callcenter.aster.dbs.dao.seat.CallSeatDao;
import com.itxinfei.callcenter.aster.dbs.dao.skill.CallSeatSkillDao;
import com.itxinfei.callcenter.aster.dbs.dao.skill.CallSkillGroupDao;
import com.itxinfei.callcenter.aster.dbs.entity.skill.CallSkillGroupDO;
import com.itxinfei.callcenter.aster.service.support.PhysicalNameResolver;
import com.itxinfei.callcenter.aster.service.support.QueueProvisioner;
import com.itxinfei.callcenter.aster.service.support.SeatQueueAvailability;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantContextHolder;
import com.itxinfei.callcenter.platform.exception.CallcenterException;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 技能组等待音乐（musiconhold）白名单口径。
 *
 * <p>后台只能填 Asterisk {@code musiconhold.conf} 里已启用的类（default、httpMusic），
 * 其他值一旦下发到 realtime 就是排队静音。这里同时钉住静态校验与 create 入口的接线，
 * 防止以后有人把校验段挪出保存路径。</p>
 */
@ExtendWith(MockitoExtension.class)
class CallSkillGroupServiceImplMusiconholdTest {

    @Mock
    private CallSkillGroupDao callSkillGroupDao;
    @Mock
    private CallSeatSkillDao callSeatSkillDao;
    @Mock
    private CallSeatDao callSeatDao;
    @Mock
    private CallRouteDao callRouteDao;
    @Mock
    private QueueProvisioner queueProvisioner;
    @Mock
    private PhysicalNameResolver physicalNameResolver;
    @Mock
    private SeatQueueAvailability seatQueueAvailability;

    private CallSkillGroupServiceImpl service;

    @BeforeEach
    void setUp() {
        TenantContextHolder.setTenantCode("000000");
        service = new CallSkillGroupServiceImpl(callSkillGroupDao, callSeatSkillDao, callSeatDao,
                callRouteDao, queueProvisioner, physicalNameResolver, seatQueueAvailability);
    }

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
    }

    @Test
    void blankAndWhitelistedClassesPass() {
        assertDoesNotThrow(() -> CallSkillGroupServiceImpl.validateMusiconhold(null));
        assertDoesNotThrow(() -> CallSkillGroupServiceImpl.validateMusiconhold(""));
        assertDoesNotThrow(() -> CallSkillGroupServiceImpl.validateMusiconhold("   "));
        assertDoesNotThrow(() -> CallSkillGroupServiceImpl.validateMusiconhold("default"));
        assertDoesNotThrow(() -> CallSkillGroupServiceImpl.validateMusiconhold("httpMusic"));
        // 两端带空白按裁切后判定
        assertDoesNotThrow(() -> CallSkillGroupServiceImpl.validateMusiconhold("  default  "));
    }

    @Test
    void illegalClassIsRejected() {
        for (String value : new String[]{"notExist", "default,httpMusic", "Default"}) {
            try {
                CallSkillGroupServiceImpl.validateMusiconhold(value);
                fail("应当拒绝等待音乐类：" + value);
            } catch (CallcenterException expected) {
                assertTrue(expected.getMessage().contains("等待音乐"), "异常消息应说明原因：" + expected.getMessage());
            }
        }
    }

    /** create 入口必须真的走这段校验：非法值在落库前抛出，且不触达队列下发 */
    @Test
    void createRejectsIllegalMusiconholdBeforeSave() {
        when(callSkillGroupDao.existsName(anyString(), isNull(), anyString())).thenReturn(false);
        try {
            service.create(group("notExist"));
            fail("非法等待音乐应在保存前被拒绝");
        } catch (CallcenterException expected) {
            assertTrue(expected.getMessage().contains("等待音乐"), "异常消息应说明原因：" + expected.getMessage());
        }
        verifyNoInteractions(queueProvisioner);
    }

    private CallSkillGroupDO group(String musiconhold) {
        return new CallSkillGroupDO()
                .setName("销售组")
                .setMusiconhold(musiconhold);
    }
}
