package com.itxinfei.callcenter.log.service.impl;

import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.log.dbs.dao.mapper.LogLoginMapper;
import com.itxinfei.callcenter.log.dbs.entity.LogLogin;
import com.itxinfei.callcenter.log.service.LoginLogService;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * @Author 心飞为你飞
 */
@Service
@AllArgsConstructor
public class LoginLogServiceImpl extends BaseServiceImpl<LogLoginMapper, LogLogin> implements LoginLogService {

    /** 与 LogLogin.loginTime 的字符串格式保持一致 */
    private static final DateTimeFormatter LOGIN_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    public boolean save(LogLogin logLogin) {
        return super.save(logLogin);
    }

    @Override
    public int deleteExpired(LocalDateTime now, int retentionDays) {
        if (retentionDays <= 0) {
            throw new IllegalArgumentException("登录日志保留天数必须大于 0，当前值=" + retentionDays);
        }
        String cutoff = cutoff(now, retentionDays);
        // login_time 存的是 yyyy-MM-dd HH:mm:ss 字符串，字典序即时间序，直接按字符串比较即可
        return getMapper().deleteReal(Wrappers.getQueryWrapper().lt(LogLogin::getLoginTime, cutoff));
    }

    /**
     * 保留期临界点：该时刻之前的记录视为过期。抽出来是为了让 180 天口径可被单测钉死。
     */
    String cutoff(LocalDateTime now, int retentionDays) {
        return now.minusDays(retentionDays).format(LOGIN_TIME_FORMATTER);
    }
}
