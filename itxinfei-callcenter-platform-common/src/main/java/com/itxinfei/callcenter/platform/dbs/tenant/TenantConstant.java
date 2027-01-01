package com.itxinfei.callcenter.platform.dbs.tenant;

import cn.hutool.core.util.RandomUtil;
import com.itxinfei.callcenter.platform.constants.StringPool;
import com.itxinfei.callcenter.platform.constants.TokenConstant;
import com.itxinfei.callcenter.platform.util.DateUtil;
import com.itxinfei.callcenter.platform.util.DesedeUtil;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.Date;
import java.util.List;

/**
 * @author itxinfei（心飞为你飞）
 */
public interface TenantConstant {

    String DEFAULT_TENANT_CODE = "000000";
    String TENANT_CODE = TokenConstant.TENANT_CODE;

    /** 租户额度默认值为不限制 **/
    Integer TENANT_ACCOUNT_NUMBER = -1;

    /**
     * @author itxinfei（心飞为你飞）
     * @Description // 创建一个租户Code（平台后台校验为 6 位数字，生成口径与之对齐，D-T9-01）
     * @date 22:18 2020/10/24 0024
     */
    static String tenantCode(List<String> list){
        String tenantCode = RandomUtil.randomNumbers(6);
        if (list.contains(tenantCode)){
            return tenantCode(list);
        }
        return tenantCode;
    }

    /**
     * @author itxinfei（心飞为你飞）
     * @Description // 获取授权码
     * @date 22:18 2020/10/24 0024
     */
    static String getLicenseKey(Integer accountNumber, Date expireTime){
        String et = Fc.isNull(expireTime)? StringPool.NULL: DateUtil.formatDateTime(expireTime);
        return DesedeUtil.encrypt(accountNumber + StringPool.SEMICOLON + et);
    }

    /**
     * @author itxinfei（心飞为你飞）
     * @Description // 获取授权码中的账号额度
     * @date 22:18 2020/10/24 0024
     */
    static long getAccountNumber(String encrypt){
        encrypt = DesedeUtil.decrypt(encrypt);
        return Fc.toLong(Fc.toStrArray(StringPool.SEMICOLON, encrypt)[0]);
    }

    /**
     * @author itxinfei（心飞为你飞）
     * @Description // 获取授权码中的账号过期时间
     * @date 22:18 2020/10/24 0024
     */
    static Date getExpireTime(String encrypt){
        encrypt = DesedeUtil.decrypt(encrypt);
        String expireTime = Fc.toStrArray(StringPool.SEMICOLON, encrypt)[1];
        if (Fc.equalsValue(expireTime,StringPool.NULL)){
            return null;
        }
        return DateUtil.parseDate(expireTime);
    }

}
