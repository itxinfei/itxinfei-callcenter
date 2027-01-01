package com.itxinfei.callcenter.platform.util;


import java.util.UUID;

/**
 * UUID 工具
 *
 * @author itxinfei（心飞为你飞）
 **/
public class UuidUtil extends cn.hutool.core.util.IdUtil {

    /**
     * 获取UUID
     *
     * @author itxinfei（心飞为你飞）
     * @return java.lang.String
     **/
    public static String getUUID() {
        return fastUUID();
    }

    /**
     * 生成10位数字型UUId
     *
     * @author itxinfei（心飞为你飞）
     * @return java.lang.String
     **/
    public static String create10UUidNum() {
        int hashCodeV = UUID.randomUUID().toString().hashCode();
        //有可能是负数
        if(hashCodeV < 0) {
            hashCodeV = - hashCodeV;
        }
        // 0 代表前面补充0
        // 4 代表长度为4
        // d 代表参数为正数型
        return String.format("%010d", hashCodeV);
    }
}

