package com.itxinfei.callcenter.aster.controller;

import com.itxinfei.callcenter.platform.exception.annotation.OperateLog;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * DNC 三域操作日志契约：名单 / 禁呼时段 / 人工覆盖的写接口必须带 {@code @OperateLog}，
 * 且 businessType 与动作一致；只读接口不得误加（加了会产生无意义的操作流水）。
 *
 * <p>背景：这三个域的写操作此前无操作留痕，运维改完只能翻库；现统一接入平台既有的
 * 注解 + 切面 + JdbcLogClient 落库链路（见 docs/64 §八十二）。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
class DncOperateLogContractTest {

    private static Optional<OperateLog> logOf(Class<?> clazz, String method) {
        return Arrays.stream(clazz.getDeclaredMethods())
                .filter(m -> m.getName().equals(method))
                .findFirst()
                .map(m -> m.getAnnotation(OperateLog.class));
    }

    private static void assertLogged(Class<?> clazz, String method, OperateLog.BusinessType expected) {
        OperateLog log = logOf(clazz, method)
                .orElseThrow(() -> new AssertionError(clazz.getSimpleName() + "#" + method + " 缺少 @OperateLog"));
        assertEquals(expected, log.businessType(), clazz.getSimpleName() + "#" + method + " businessType 口径不一致");
        assertTrue(log.isSaveLog(), clazz.getSimpleName() + "#" + method + " 默认应落库");
    }

    private static void assertNotLogged(Class<?> clazz, String method) {
        assertFalse(logOf(clazz, method).isPresent(), clazz.getSimpleName() + "#" + method + " 是只读接口，不该记操作日志");
    }

    @Test
    void dnc名单写操作均留痕() {
        assertLogged(DncController.class, "save", OperateLog.BusinessType.INSERT);
        assertLogged(DncController.class, "update", OperateLog.BusinessType.UPDATE);
        assertLogged(DncController.class, "remove", OperateLog.BusinessType.DELETE);
        assertLogged(DncController.class, "changeEnabled", OperateLog.BusinessType.UPDATE);
        assertLogged(DncController.class, "importPhones", OperateLog.BusinessType.IMPORT);
        assertNotLogged(DncController.class, "page");
        assertNotLogged(DncController.class, "detail");
        assertNotLogged(DncController.class, "check");
    }

    @Test
    void 禁呼时段写操作均留痕() {
        assertLogged(QuietPeriodController.class, "save", OperateLog.BusinessType.INSERT);
        assertLogged(QuietPeriodController.class, "update", OperateLog.BusinessType.UPDATE);
        assertLogged(QuietPeriodController.class, "remove", OperateLog.BusinessType.DELETE);
        assertLogged(QuietPeriodController.class, "changeEnabled", OperateLog.BusinessType.UPDATE);
        assertNotLogged(QuietPeriodController.class, "list");
        assertNotLogged(QuietPeriodController.class, "now");
    }

    @Test
    void 人工覆盖写操作均留痕() {
        assertLogged(CallDncOverrideController.class, "save", OperateLog.BusinessType.INSERT);
        assertLogged(CallDncOverrideController.class, "update", OperateLog.BusinessType.UPDATE);
        assertLogged(CallDncOverrideController.class, "remove", OperateLog.BusinessType.DELETE);
        assertNotLogged(CallDncOverrideController.class, "page");
        assertNotLogged(CallDncOverrideController.class, "detail");
    }
}
