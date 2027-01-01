package com.itxinfei.callcenter.platform.util;

import cn.hutool.crypto.Mode;
import cn.hutool.crypto.Padding;
import cn.hutool.crypto.symmetric.DES;

/**
 * DES加密
 *
 * @author itxinfei（心飞为你飞）
 **/
public class DesUtil {

    /**
     * 对数据进行DES加密
     *
     * @author itxinfei（心飞为你飞）
     * @param data 要加密的数据
     * @param key 密钥
     * @return java.lang.String
     **/
    public static String encrypt(final String data,final String key) {
        return encrypt(Mode.ECB,Padding.PKCS5Padding,data,key);
    }

    /**
     * 对数据进行DES解密
     *
     * @author itxinfei（心飞为你飞）
     * @param data 要解密的数据
     * @param key 密钥
     * @return java.lang.String
     **/
    public static String decrypt(final String data, final String key) {
        return decrypt(Mode.ECB,Padding.PKCS5Padding,data,key);
    }

    /**
     * 对数据进行DES加密
     *
     * @author itxinfei（心飞为你飞）
     * @param mode 加密模式
     * @param data 要加密的数据
     * @param key 密钥
     * @return java.lang.String
     **/
    public static String encrypt(final Mode mode,final String data,final String key) {
        return encrypt(mode,Padding.PKCS5Padding,data,key);
    }

    /**
     * 对数据进行DES解密
     *
     * @author itxinfei（心飞为你飞）
     * @param mode 加密模式
     * @param data 要解密的数据
     * @param key 密钥
     * @return java.lang.String
     **/
    public static String decrypt(final Mode mode,final String data, final String key) {
        return decrypt(mode,Padding.PKCS5Padding,data,key);
    }

    /**
     * 对数据进行DES加密
     *
     * @author itxinfei（心飞为你飞）
     * @param padding 补码方式
     * @param data 要加密的数据
     * @param key 密钥
     * @return java.lang.String
     **/
    public static String encrypt(final Padding padding,final String data,final String key) {
        return encrypt(Mode.ECB,padding,data,key);
    }

    /**
     * 对数据进行DES解密
     *
     * @author itxinfei（心飞为你飞）
     * @param padding 补码方式
     * @param data 要解密的数据
     * @param key 密钥
     * @return java.lang.String
     **/
    public static String decrypt(final Padding padding,final String data, final String key) {
        return decrypt(Mode.ECB,padding,data,key);
    }

    /**
     * 对数据进行DES加密
     *
     * @author itxinfei（心飞为你飞）
     * @param mode 加密模式
     * @param padding 补码方式
     * @param data 要加密的数据
     * @param key 密钥
     * @return java.lang.String
     **/
    public static String encrypt(final Mode mode, final Padding padding,final String data,final String key) {
        return new DES(mode, padding, StringUtil.utf8Bytes(key)).encryptHex(data);
    }

    /**
     * 对数据进行DES解密
     *
     * @author itxinfei（心飞为你飞）
     * @param mode 加密模式
     * @param padding 补码方式
     * @param data 要解密的数据
     * @param key 密钥
     * @return java.lang.String
     **/
    public static String decrypt(final Mode mode, final Padding padding,final String data, final String key) {
        return StringUtil.trim(new DES(mode, padding, StringUtil.utf8Bytes(key)).decryptStr(data));
    }

}