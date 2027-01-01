package com.itxinfei.callcenter.system.service.role.impl;

import com.itxinfei.callcenter.platform.exception.CallcenterException;
import com.itxinfei.callcenter.system.dbs.dao.role.CoreFunctionDao;
import com.itxinfei.callcenter.system.dbs.dao.role.CoreRoleFunctionDao;
import com.itxinfei.callcenter.system.service.role.CoreRoleService;
import com.itxinfei.callcenter.system.vo.RoleFunctionSaveVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * D-T8-01 回归：角色功能保存必须先校验 roleId 存在。
 *
 * <p>原实现用 {@code notNull(Boolean)} 判存在性，而 {@code existsByField} 不存在时返回 {@code FALSE}（非 null），
 * 断言永不触发，导致可对不存在的 roleId 写入孤儿权限行。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CoreRoleFunctionServiceImplTest {

    @Mock
    private CoreRoleFunctionDao coreRoleFunctionDao;
    @Mock
    private CoreFunctionDao coreFunctionDao;
    @Mock
    private CoreRoleService coreRoleService;

    private CoreRoleFunctionServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new CoreRoleFunctionServiceImpl(coreRoleFunctionDao, coreFunctionDao, coreRoleService);
    }

    @Test
    void addRoleFunctions_rejectsMissingRole() {
        when(coreRoleService.existsByField(any(), any())).thenReturn(false);

        RoleFunctionSaveVO vo = new RoleFunctionSaveVO();
        vo.setRoleId(999L);

        CallcenterException ex = assertThrows(CallcenterException.class,
                () -> service.addRoleFunctions(vo));

        assertTrue(ex.getMessage().contains("未找到"), "实际消息: " + ex.getMessage());
        // 拒绝必须发生在动数据之前
        verify(coreRoleFunctionDao, never()).removeRealByRoleId(any());
    }
}
