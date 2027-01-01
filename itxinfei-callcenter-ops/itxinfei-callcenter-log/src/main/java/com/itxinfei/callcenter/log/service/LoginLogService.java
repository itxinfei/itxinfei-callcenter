package com.itxinfei.callcenter.log.service;

import com.itxinfei.callcenter.log.dbs.entity.LogLogin;

import java.time.LocalDateTime;

/**
 * 登录日志服务
 *
 * @author itxinfei（心飞为你飞）
 */
public interface LoginLogService {

    /**
     * 保存一条登录记录
     *
     * @param logLogin 登录日志
     * @return 是否保存成功
     */
    boolean save(LogLogin logLogin);

    /**
     * 删除保留期之外的登录日志
     *
     * @param now           当前时间
     * @param retentionDays 保留天数（合规口径 180）
     * @return 删除行数
     */
    int deleteExpired(LocalDateTime now, int retentionDays);
}
