package com.itxinfei.callcenter.auth.audit;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.auth.dto.TokenParameter;
import com.itxinfei.callcenter.common.constants.AppConstant;
import com.itxinfei.callcenter.platform.exception.client.LogClient;
import com.itxinfei.callcenter.platform.exception.model.LoginLogDTO;
import com.itxinfei.callcenter.platform.log.audit.AuditLog;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.util.WebUtil;
import com.itxinfei.callcenter.user.api.dto.CoreUserDTO;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 登录审计：把「谁 / 什么授权方式 / 从哪个 IP / 成没成」落库 + 写 180 天审计文件。
 *
 * <p>放在 auth 而不是 platform-common：只有认证服务知道登录的成败与授权类型。</p>
 *
 * <p>日志客户端用 {@link ObjectProvider} 取：BOOT 模式下是 {@code JdbcLogClient}，CLOUD 模式下是
 * Feign 转发到 log 服务；两者都没有时（比如本地起服务没连库）只留审计文件，不拖垮登录主流程。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LoginAuditRecorder {

    private static final DateTimeFormatter LOGIN_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final int RESULT_SUCCESS = 0;
    private static final int RESULT_FAIL = 1;

    private final ObjectProvider<LogClient> logClient;

    /**
     * 记录登录成功
     *
     * @param user      登录成功的用户
     * @param parameter 登录参数（取授权类型、客户端）
     */
    public void recordSuccess(CoreUserDTO user, TokenParameter parameter) {
        record(user.getLoginId(), user.getNickName(), parameter, true, null);
    }

    /**
     * 记录登录失败
     *
     * @param parameter 登录参数（此时还拿不到用户信息）
     * @param reason    失败原因，会截断到 200 字符入库
     */
    public void recordFail(TokenParameter parameter, String reason) {
        record(resolveUserCode(parameter), null, parameter, false, reason);
    }

    private void record(String userCode, String userName, TokenParameter parameter,
                        boolean success, String reason) {
        try {
            LoginLogDTO dto = new LoginLogDTO();
            // 登录账号可能为空（如密码登录但账号填错），至少保证入库不为 null
            dto.setUserCode(Fc.isBlank(userCode) ? "unknown" : userCode);
            dto.setUserName(userName);
            dto.setGrantType(parameter.getGrantType());
            dto.setClientCode(resolveClientCode());
            dto.setServerName(AppConstant.ITXINFEI_CALLCENTER_AUTH);
            dto.setLoginTime(LocalDateTime.now().format(LOGIN_TIME_FORMATTER));
            dto.setLoginIp(resolveIp());
            dto.setResult(success ? RESULT_SUCCESS : RESULT_FAIL);
            dto.setFailReason(success ? null : abbreviate(reason));

            LogClient client = logClient.getIfAvailable();
            if (Fc.notNull(client)) {
                client.saveLoginLog(dto);
            }

            AuditLog.info("[" + (success ? "登录成功" : "登录失败") + "] "
                    + dto.getUserCode() + " 请求/auth/login; grantType=" + dto.getGrantType()
                    + "; ip=" + dto.getLoginIp() + (success ? "" : "; reason=" + dto.getFailReason()));
        } catch (Exception e) {
            // 审计失败不能影响登录结果
            log.warn("[登录审计] 记录失败：{}", e.getMessage());
        }
    }

    /**
     * 失败时拿不到用户，从入参里尽量还原账号：优先 loginId，其次手机号
     */
    private String resolveUserCode(TokenParameter parameter) {
        if (Fc.isNotBlank(parameter.getLoginId())) {
            return parameter.getLoginId();
        }
        return parameter.getPhone();
    }

    /**
     * 客户端编码在认证前请求里可能取不到（无请求上下文、无头），取不到就留空，不能因此丢掉整条审计
     */
    private String resolveClientCode() {
        try {
            return com.itxinfei.callcenter.platform.auth.utils.ShieldUtil.getClientCodeFromHeader();
        } catch (Exception e) {
            return "";
        }
    }

    private String resolveIp() {
        try {
            HttpServletRequest request = WebUtil.getRequest();
            if (Fc.isNull(request)) {
                return "";
            }
            String ip = WebUtil.getIp(request);
            return Fc.isBlank(ip) ? "" : ip;
        } catch (Exception e) {
            return "";
        }
    }

    private String abbreviate(String reason) {
        if (Fc.isBlank(reason)) {
            return "未知原因";
        }
        return org.apache.commons.lang3.StringUtils.substring(reason, 0, 200);
    }
}
