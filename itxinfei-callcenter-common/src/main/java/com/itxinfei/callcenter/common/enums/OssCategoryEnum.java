package com.itxinfei.callcenter.common.enums;

import com.itxinfei.callcenter.platform.util.Fc;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * OSS 类型
 *
 * @author itxinfei（心飞为你飞）
 **/
@AllArgsConstructor
@Getter
public enum OssCategoryEnum {

    /**
     * 阿里云
     **/
    ALI("ali", "阿里云"),
    /**
     * 七牛云
     **/
    QN("qiniu", "七牛云"),
    /**
     * 亚马逊
     **/
    AWS("aws", "亚马逊"),
    /**
     * 服务器
     **/
    SERVER("服务器", "服务器"),
    /**
     * 数据库
     **/
    DATABASE("数据库", "数据库"),
    /**
     * FASTDFS
     **/
    FASTDFS("fastdfs", "FASTDFS");

    private final String value;
    private final String name;

    public static String getName(String value) {
        OssCategoryEnum[] businessModeEnums = values();
        for (OssCategoryEnum businessModeEnum : businessModeEnums) {
            if (businessModeEnum.value.equals(value)) {
                return businessModeEnum.name;
            }
        }
        return null;
    }

    public static OssCategoryEnum getEnum(String value) {
        return Arrays.stream(values()).filter(e-> Fc.equalsValue(e.value, value)).findFirst()
                .orElseThrow(()->new IllegalArgumentException("未找到OSS_TYPE=" + value));
    }

}
