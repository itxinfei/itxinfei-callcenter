package com.itxinfei.callcenter.platform.util.user;


import com.itxinfei.callcenter.platform.util.user.model.UserDto;

/**
 * 错误日志和操作日志还有数据库记录需要记录用户信息则实现这个接口返回用户信息即可
 *
 * @author itxinfei（心飞为你飞）
 */
public interface UserConfig {

    UserDto queryUser();
}
