package com.itxinfei.callcenter.platform.util.support;

/**
 * 由 jpower {@code top.jpower.core.util.support.ThrowableSupplier} 内化而来。
 *
 * @author itxinfei
 */
@FunctionalInterface
public interface ThrowableSupplier<T> {

    /**
     * Gets a result.
     *
     * @return a result
     */
    T get() throws Throwable;

}