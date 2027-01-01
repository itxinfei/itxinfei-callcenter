package com.itxinfei.callcenter.aster.service.impl;

import com.itxinfei.callcenter.aster.constants.DncScopeEnum;
import com.itxinfei.callcenter.aster.constants.DncSourceEnum;
import com.itxinfei.callcenter.aster.dbs.dao.dnc.CallDncDao;
import com.itxinfei.callcenter.aster.dbs.dao.dnc.CallDncOverrideDao;
import com.itxinfei.callcenter.aster.dbs.entity.dnc.CallDncDO;
import com.itxinfei.callcenter.aster.dbs.entity.dnc.CallDncOverrideDO;
import com.itxinfei.callcenter.aster.pojo.dto.DncCheckResult;
import com.itxinfei.callcenter.aster.pojo.vo.dnc.DncImportResultVO;
import com.itxinfei.callcenter.aster.pojo.vo.dnc.DncImportVO;
import com.itxinfei.callcenter.platform.exception.CallcenterException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 禁呼名单批量导入口径：规范化、批内/库内去重、来源与启用态固定。
 *
 * @author itxinfei（心飞为你飞）
 */
class CallDncServiceImplTest {

    private final CallDncDao dao = mock(CallDncDao.class);
    private final CallDncOverrideDao overrideDao = mock(CallDncOverrideDao.class);
    private final CallDncServiceImpl service = new CallDncServiceImpl(dao, overrideDao);

    private static DncImportVO request(String phones) {
        DncImportVO vo = new DncImportVO();
        vo.setPhones(phones);
        return vo;
    }

    @Test
    void importInsertsFreshAndCountsSkips() {
        // 13800001234 出现两次（批内重复），13900005678 是新的，13700009999 库里已有
        when(dao.listExistingPhones(anyCollection())).thenReturn(Set.of("13700009999"));
        when(dao.saveBatch(any())).thenReturn(true);

        DncImportResultVO result = service.importPhones(
                request("13800001234,13800001234\n13900005678;13700009999"));

        // 解析 4 条：批内重复的 13800001234 只入库一次，库内已有的 13700009999 跳过
        assertEquals(2, result.getImported());
        assertEquals(2, result.getDuplicateSkipped());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<CallDncDO>> captor = ArgumentCaptor.forClass(List.class);
        verify(dao).saveBatch(captor.capture());
        List<String> phones = captor.getValue().stream().map(CallDncDO::getPhone).toList();
        assertEquals(List.of("13800001234", "13900005678"), phones);
        CallDncDO row = captor.getValue().get(0);
        assertEquals(DncSourceEnum.IMPORT, row.getSource());
        assertTrue(row.getEnabled());
    }

    @Test
    void importNormalizesPhoneBeforeSaving() {
        when(dao.listExistingPhones(anyCollection())).thenReturn(Set.of());
        when(dao.saveBatch(any())).thenReturn(true);

        DncImportResultVO result = service.importPhones(request("+86 138-0000-1234"));

        assertEquals(1, result.getImported());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<CallDncDO>> captor = ArgumentCaptor.forClass(List.class);
        verify(dao).saveBatch(captor.capture());
        assertEquals("13800001234", captor.getValue().get(0).getPhone());
    }

    @Test
    void importRejectsInvalidPhoneAndWritesNothing() {
        assertThrows(CallcenterException.class, () -> service.importPhones(request("13800001234,abc")));
        verify(dao, never()).saveBatch(any());
    }

    @Test
    void importWithNoValidPhoneFails() {
        assertThrows(CallcenterException.class, () -> service.importPhones(request("   ")));
        verify(dao, never()).saveBatch(any());
    }

    @Test
    void importKeepsAllWhenNoneExists() {
        when(dao.listExistingPhones(anyCollection())).thenReturn(Set.of());
        when(dao.saveBatch(any())).thenReturn(true);

        DncImportResultVO result = service.importPhones(request("13800001234,13900005678"));

        assertEquals(2, result.getImported());
        assertEquals(0, result.getDuplicateSkipped());
        verify(dao).saveBatch(any());
    }

    // ---------------- check 三层判定（C2） ----------------

    @Test
    void checkBlocksOnTenantList() {
        when(overrideDao.listActive(any(), any())).thenReturn(List.of());
        when(dao.listEnabledForTenant(any(), any())).thenReturn(List.of(
                dnc("13800001234", DncScopeEnum.TENANT, "000001")));

        DncCheckResult result = service.check("+86 138-0000-1234", "000001");

        assertTrue(result.isBlocked());
        assertEquals("TENANT", result.getRuleLevel());
    }

    @Test
    void checkGlobalBeatsTenantAndAllowOverrideConsumesSingle() {
        when(overrideDao.listActive(any(), any())).thenReturn(List.of(
                override(7L, CallDncOverrideDO.MODE_ALLOW, CallDncOverrideDO.EFFECT_SINGLE)));
        when(dao.listEnabledForTenant(any(), any())).thenReturn(List.of(
                dnc("13800001234", DncScopeEnum.GLOBAL, "GLOBAL")));

        DncCheckResult result = service.check("13800001234", "000001");

        // 人工放行压过全局名单；单次例外应被消费，下一通重新按名单判定
        org.junit.jupiter.api.Assertions.assertFalse(result.isBlocked());
        verify(overrideDao).consume(7L);
    }

    @Test
    void checkBlockOverrideBeatsGlobal() {
        when(overrideDao.listActive(any(), any())).thenReturn(List.of(
                override(8L, CallDncOverrideDO.MODE_BLOCK, CallDncOverrideDO.EFFECT_PERMANENT)));

        DncCheckResult result = service.check("13800001234", "000001");

        assertTrue(result.isBlocked());
        assertEquals("OVERRIDE", result.getRuleLevel());
        verify(overrideDao, never()).consume(any());
    }

    @Test
    void checkAllowsWhenNothingMatches() {
        when(overrideDao.listActive(any(), any())).thenReturn(List.of());
        when(dao.listEnabledForTenant(any(), any())).thenReturn(List.of());

        assertFalse(service.check("13800001234", "000001").isBlocked());
    }

    private static CallDncDO dnc(String phone, DncScopeEnum scope, String tenantCode) {
        // 逐行 set：父类 TenantEntity 的链式 setter 返回父类型，一路 chain 下来会丢子类方法
        CallDncDO row = new CallDncDO();
        row.setPhone(phone);
        row.setScope(scope);
        row.setTenantCode(tenantCode);
        return row;
    }

    private static CallDncOverrideDO override(Long id, String mode, String effect) {
        return new CallDncOverrideDO().setId(id).setPhone("13800001234").setMode(mode).setEffect(effect);
    }
}
