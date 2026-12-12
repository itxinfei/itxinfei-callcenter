package com.itxinfei.callcenter.platform.exception.handler;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 全局异常处理器的根包解析必须容错：
 * SpringUtil 拿不到主类时（容器 refresh 早期 / fat jar 推断失败），
 * 旧实现会让 RootPackageHolder 静态初始化抛错，异常处理器整体失效，
 * 所有业务报错被吞成 500。这里锁死兜底行为。
 */
class CallcenterExceptionHandlerRootPackageTest {

    @Test
    void rootPackageFallsBackWhenMainClassUnavailable() throws Exception {
        Method rootPackage = CallcenterExceptionHandler.class.getDeclaredMethod("rootPackage");
        rootPackage.setAccessible(true);

        Object value = rootPackage.invoke(null);

        assertNotNull(value, "根包名不能为 null，否则堆栈过滤会 NPE");
        assertFalse(value.toString().isBlank(), "根包名不能是空白");
        assertTrue(value.toString().startsWith("com.itxinfei.callcenter"),
                "兜底根包应是项目统一基础包，实际=" + value);
    }
}
