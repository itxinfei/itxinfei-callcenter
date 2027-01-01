package com.itxinfei.callcenter.platform.util.support;

/**
 *
 * @author itxinfei（心飞为你飞）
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