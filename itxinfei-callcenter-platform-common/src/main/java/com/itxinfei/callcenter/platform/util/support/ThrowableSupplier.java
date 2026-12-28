package com.itxinfei.callcenter.platform.util.support;

/**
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