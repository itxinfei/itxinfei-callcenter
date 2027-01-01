package com.itxinfei.callcenter.user.api.cache;

import com.itxinfei.callcenter.common.constants.CacheNames;
import com.itxinfei.callcenter.platform.redis.cache.CacheUtil;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.platform.util.SpringUtil;
import com.itxinfei.callcenter.user.api.dto.CoreUserDTO;
import com.itxinfei.callcenter.user.api.feign.UserClient;

import java.util.List;

/**
 * 用户缓存
 *
 * @author itxinfei（心飞为你飞）
 **/
public class UserCache {

    private static final UserClient USER_CLIENT;

    static {
        USER_CLIENT = SpringUtil.getBean(UserClient.class);
    }

    /**
     * 通过手机号查询用户
     *
     * @author itxinfei（心飞为你飞）
     * @param telephone 手机号
     * @param tenantCode 租户CODE
     * @return 用户信息
     **/
    public static CoreUserDTO getUserByPhone(String telephone, String tenantCode) {
        return CacheUtil.get(CacheNames.USER_KEY,CacheNames.USER_PHPNE_KEY, telephone,() -> {
            R<CoreUserDTO> r = USER_CLIENT.queryUserByPhone(telephone,tenantCode);
            return r.getData();
        });
    }

    /**
     * 通过账号查询用户
     *
     * @author itxinfei（心飞为你飞）
     * @param loginId 账号
     * @param tenantCode 租户CODE
     * @return 用户信息
     **/
	public static CoreUserDTO getUserByLoginId(String loginId, String tenantCode) {
        return CacheUtil.get(CacheNames.USER_KEY,CacheNames.USER_LOGINID_KEY,tenantCode+loginId,() -> {
            R<CoreUserDTO> r = USER_CLIENT.queryUserByLoginId(loginId,tenantCode);
            return r.getData();
        });
	}

    /**
     * 获取用户的所有角色ID
     *
     * @author itxinfei（心飞为你飞）
     * @param userId 用户ID
     * @return 角色ID列表
     **/
    public static List<Long> getRoleIds(Long userId) {
        return CacheUtil.get(CacheNames.USER_KEY,CacheNames.USER_ROLEID_KEY,userId,() -> {
            R<List<Long>> r = USER_CLIENT.getRoleIds(userId);
            return r.getData();
        });
    }

    /**
     * 通过第三方CODE获取用户
     *
     * @author itxinfei（心飞为你飞）
     * @param otherCode 三方CODE
     * @param tenantCode 租户
     * @return 用户信息
     **/
    public static CoreUserDTO getUserByCode(String otherCode, String tenantCode) {
        return CacheUtil.get(CacheNames.USER_KEY,CacheNames.USER_OTHERCODE_KEY,otherCode,() -> {
            R<CoreUserDTO> r = USER_CLIENT.queryUserByCode(otherCode,tenantCode);
            return r.getData();
        });
    }

    /**
     * 通过ID获取用户信息
     *
     * @author itxinfei（心飞为你飞）
     * @param userId 用户ID
     * @return 用户信息
     **/
    public static CoreUserDTO getById(Long userId) {
        return CacheUtil.get(CacheNames.USER_KEY,CacheNames.USER_DETAIL_KEY, userId,() -> {
            R<CoreUserDTO> r = USER_CLIENT.get(userId);
            return r.getData();
        });
    }

}
