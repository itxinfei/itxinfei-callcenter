package com.itxinfei.callcenter.auth.controller;

import cn.hutool.core.lang.Validator;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.NumberUtil;
import com.itxinfei.callcenter.platform.util.support.mail.MailHelper;
import com.wf.captcha.SpecCaptcha;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import com.itxinfei.callcenter.auth.auth.TokenGranterBuilder;
import com.itxinfei.callcenter.auth.auth.granter.RefreshTokenGranter;
import com.itxinfei.callcenter.auth.dto.AuthInfo;
import com.itxinfei.callcenter.auth.dto.TokenParameter;
import com.itxinfei.callcenter.auth.utils.TokenUtil;
import com.itxinfei.callcenter.auth.vo.CaptchaVO;
import com.itxinfei.callcenter.auth.vo.ResetUserVO;
import com.itxinfei.callcenter.common.constants.CacheNames;
import com.itxinfei.callcenter.common.constants.ParamsConstants;
import com.itxinfei.callcenter.common.enums.LoginLimitEnum;
import com.itxinfei.callcenter.common.enums.UserTypeEnum;
import com.itxinfei.callcenter.common.validated.Mobile;
import com.itxinfei.callcenter.platform.auth.dto.UserInfo;
import com.itxinfei.callcenter.platform.auth.utils.JwtUtil;
import com.itxinfei.callcenter.platform.auth.utils.ShieldUtil;
import com.itxinfei.callcenter.platform.argument.RequestSingleBody;
import com.itxinfei.callcenter.platform.controller.BaseController;
import com.itxinfei.callcenter.platform.dbs.tenant.CallcenterTenantProperties;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.redis.cache.RedisService;
import com.itxinfei.callcenter.platform.swagger.property.SwaggerProperties;
import com.itxinfei.callcenter.platform.constants.CallcenterConstants;
import com.itxinfei.callcenter.platform.constants.StringPool;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.platform.util.*;
import com.itxinfei.callcenter.resource.api.dto.SmsValidateDTO;
import com.itxinfei.callcenter.resource.api.feign.SmsClient;
import com.itxinfei.callcenter.system.api.cache.SystemCache;
import com.itxinfei.callcenter.system.api.cache.param.ParamCache;
import com.itxinfei.callcenter.system.api.dto.ClientDTO;
import com.itxinfei.callcenter.system.api.dto.TenantDTO;
import com.itxinfei.callcenter.user.api.cache.UserCache;
import com.itxinfei.callcenter.user.api.dto.CoreUserDTO;
import com.itxinfei.callcenter.user.api.feign.UserClient;

import java.util.Collections;
import java.util.Date;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import static com.itxinfei.callcenter.common.constants.CacheNames.TOKEN_USER_KEY;
import static com.itxinfei.callcenter.common.constants.ServiceCodeConstants.*;
import static com.itxinfei.callcenter.platform.dbs.tenant.TenantConstant.DEFAULT_TENANT_CODE;
import static com.itxinfei.callcenter.platform.dbs.tenant.TenantConstant.getExpireTime;

/**
 * 登录相关
 *
 * @author itxinfei（心飞为你飞）
 */
@Tag(name = "授权相关")
@Validated
@RestController
@RequestMapping("/auth")
@SecurityRequirement(name = SwaggerProperties.CLIENT)
@RequiredArgsConstructor
public class AuthController extends BaseController {

    private final RedisService redisService;
    private final CallcenterTenantProperties tenantProperties;
    private final TokenGranterBuilder granterBuilder;
    private final UserClient userClient;
    private final SmsClient smsClient;
    private final MailHelper mailHelper;
    private final com.itxinfei.callcenter.auth.audit.LoginAuditRecorder loginAuditRecorder;

    private static final String VALIDATE_SMS_CODE = "validate";

    @Operation(summary = "用户登录",description = "客户端识别码头：itxinfei-callcenter-auth，值为 Basic + base64(clientCode+\":\"+clientSecret)；<br/>" +
            "&nbsp;&nbsp;&nbsp;clientCode和clientSecret的值由后端统一提供，不同的登录客户端值也不一样。<br/>" +
            "token如何使用：业务请求把 tokenType+\" \"+token 放到 Authorization 头；具体写法如下；<br/>" +
            "&nbsp;&nbsp;&nbsp;Authorization=itxinfei-callcenter+\" \"+token（tokenType 即 itxinfei-callcenter）。<br/>" +
            "注意：itxinfei-callcenter-auth-pass / data-scope 为服务端内部信任头，不接受入站传入。")
    @PostMapping(value = "/login",produces="application/json")
    public R<AuthInfo> login(@Valid @RequestBody TokenParameter parameter) {

		if (tenantProperties.getEnable()){
			CallcenterAssert.notEmpty(parameter.getTenantCode(),CallcenterError.Arg, TENANT_CODE_NOT_NULL);
			if (!Fc.equalsValue(DEFAULT_TENANT_CODE,parameter.getTenantCode())){
				TenantDTO tenant = SystemCache.getTenantByCode(parameter.getTenantCode());
				if (Fc.isNull(tenant)){
					loginAuditRecorder.recordFail(parameter, "租户不存在");
					return R.notFind("租户不存在");
				}
				if (!Fc.equalsValue(1, tenant.getEnabled())) {
					loginAuditRecorder.recordFail(parameter, "租户已停用");
					return R.busFail("租户已停用");
				}
				Date expireTime = getExpireTime(tenant.getLicenseKey());
				if (Fc.notNull(tenant.getExpireTime()) && Fc.notNull(expireTime) && DateUtil.compare(DateUtil.date(),expireTime) > 0){
					loginAuditRecorder.recordFail(parameter, "租户已过期");
					return R.busFail("租户已过期");
				}
			}
		}

        parameter.setUserType(Fc.toStr(getRequest().getHeader(TokenUtil.USER_TYPE_HEADER_KEY), TokenUtil.DEFAULT_USER_TYPE));

		CoreUserDTO user;
		try {
			user = granterBuilder.getGranter(parameter.getGrantType()).grant(parameter);
		} catch (Exception e) {
			// 密码错误、验证码错误等都在 granter 里抛异常，这里兜住并留痕，再把异常交给全局处理
			loginAuditRecorder.recordFail(parameter, "登录校验未通过:" + e.getMessage());
			throw e;
		}

        if (Fc.isNull(user) || Fc.isNull(user.getId())) {
            loginAuditRecorder.recordFail(parameter, TokenUtil.USER_NOT_FOUND);
            return R.fail(TokenUtil.USER_NOT_FOUND);
        }

        //判断单端登录
		ClientDTO client = SystemCache.getClientByClientCode(ShieldUtil.getClientCodeFromHeader());
        if (StringUtil.equalsIgnoreCase(client.getLoginLimit(), LoginLimitEnum.ONE.getValue())){
            Set<String> keys = redisService.scanKeys(TOKEN_USER_KEY+user.getId()+ StringPool.COLON + StringPool.ASTERISK);
            keys.forEach(key->{
                Map<String,Object> map = (Map<String, Object>) redisService.valueOps().get(key);
                if (Fc.equalsValue(MapUtil.getStr(map,"client"),client.getClientCode())){
                    loginAuditRecorder.recordFail(parameter, "该账号已在其他端登录");
                    CallcenterAssert.createException(CallcenterError.RateLimit);
                }
            });
        } else if(StringUtil.equalsIgnoreCase(client.getLoginLimit(), LoginLimitEnum.SQUEEZE.getValue())){
            Set<String> keys = redisService.scanKeys(TOKEN_USER_KEY+user.getId()+ StringPool.COLON + StringPool.ASTERISK);
            keys.forEach(key->{
                Map<String,Object> map = (Map<String, Object>) redisService.valueOps().get(key);
                if (Fc.equalsValue(MapUtil.getStr(map,"client"),client.getClientCode())){
                    String token = StringUtil.split(key,StringPool.COLON).get(4);
                    redisService.delete(CacheNames.TOKEN_URL_KEY+token);
                    redisService.delete(CacheNames.TOKEN_DATA_SCOPE_KEY+token);
                    redisService.delete(TOKEN_USER_KEY+user.getId()+ StringPool.COLON +token);
                }
            });
        }

        // 登录成功要刷新用户登录数据
        // 刷新 token 只是续期，不算一次新登录，避免审计里把续期算成登录
        if (!Fc.equalsValue(parameter.getGrantType(), RefreshTokenGranter.GRANT_TYPE)){
            userClient.updateLoginCount(user.getId());
            loginAuditRecorder.recordSuccess(user, parameter);
        }

        return R.data(TokenUtil.createAuthInfo(user));
    }

    @Operation(summary = "退出登录")
    @GetMapping(value = "/logout", produces="application/json")
    public R<String> loginOut(@Parameter(description = "用户ID",required = true) @NotNull(message = "用户ID不可为空") @RequestParam Long userId) {
        UserInfo user = ShieldUtil.getUser();
        if(Fc.notNull(user) && NumberUtil.equals(userId, user.getUserId())){
            getRequest().getSession().invalidate();
            redisService.delete(CacheNames.TOKEN_URL_KEY+ JwtUtil.getToken(getRequest()));
            redisService.delete(CacheNames.TOKEN_DATA_SCOPE_KEY+JwtUtil.getToken(getRequest()));
            redisService.delete(TOKEN_USER_KEY+userId+ StringPool.COLON +JwtUtil.getToken(getRequest()));
            // 一并删除该用户的 refresh token 登记：退出后旧 refresh 立即失效，不能无限续期（按用户维度，各端登录凭证同时失效）
            redisService.delete(CacheNames.TOKEN_REFRESH_KEY + userId);
            String cookieToken = WebUtil.getCookieVal(CallcenterConstants.AUTH_HEADER);
            if (Fc.isNotBlank(cookieToken)){
                WebUtil.removeCookie(WebUtil.getResponse(), CallcenterConstants.AUTH_HEADER);
            }
		}
		return R.ok();
	}

    @Operation(summary = "获取验证码")
    @GetMapping("/captcha")
    public R<CaptchaVO> captcha() {
        SpecCaptcha specCaptcha = new SpecCaptcha(130, 48, 4);
        String verCode = specCaptcha.text().toLowerCase();
        String key = Fc.randomUUID();
        // 存入redis并设置过期时间为30分钟
        redisService.valueOps().set(CacheNames.CAPTCHA_KEY + key, verCode, 30L, TimeUnit.MINUTES);
        // 将key和base64返回给前端
        return R.data(new CaptchaVO().setKey(key).setImage(specCaptcha.toBase64()));
    }

    @Operation(summary = "发送手机验证码")
    @GetMapping(value = "/captcha/{phone}",produces="application/json")
    public R<Boolean> phoneCaptcha(@Parameter(description = "手机号", required = true) @Mobile @PathVariable("phone") String phone) {
		return smsClient.sendValidate(new SmsValidateDTO().setCode(VALIDATE_SMS_CODE).setPhone(phone));
    }

    @Operation(summary = "发送邮箱验证码")
    @GetMapping(value = "/sendEmailCode/{email}",produces="application/json")
    public R<String> sendEmailCode(@Parameter(description = "邮箱", required = true) @PathVariable("email") String email) {

        CallcenterAssert.isTrue(Validator.isEmail(email), CallcenterError.Business, "邮箱 不合法");
        // 频控：同一邮箱 5 分钟内只允许发一次，防邮件轰炸
        String rateKey = "email:code:" + email;
        if (Fc.notNull(redisService.valueOps().get(rateKey))) {
            CallcenterAssert.createException(CallcenterError.RateLimit, "验证码已发送，请 5 分钟后再试");
        }

        String code = RandomUtil.random6Num();
        String msgId = mailHelper.sendText(email, "心飞邮件", "您得验证码："+code+",五分钟内有效");
        redisService.valueOps().set("email:"+email+":"+msgId, code ,5L, TimeUnit.MINUTES);
        redisService.valueOps().set(rateKey, "1", 5L, TimeUnit.MINUTES);
        return R.data(msgId);
    }

	@Operation(summary = "发送忘记密码链接")
	@PostMapping(value = "/sendForgetPasswordLink",produces="application/json")
	public R<ResetUserVO> sendForgetPasswordLink(@Parameter(description = "邮箱", required = true) @RequestSingleBody("email") String email,
												 @Parameter(description = "域名", required = true) @RequestSingleBody("domain") String domain,
												 @Parameter(description = "租户编码", required = true) @RequestSingleBody("tenantCode") String tenantCode) {
		CallcenterAssert.isTrue(Validator.isEmail(email), CallcenterError.Business, "邮箱 不合法");
		if (!ParamCache.getBoolean(ParamsConstants.IS_FORGET_PASSWORD,Boolean.FALSE)){
			return R.fail(NOT_OPEN_FORGET_PASSWORD);
		}
		// 频控：同一邮箱 5 分钟内只允许发一次重置链接，防邮件轰炸与凭证重刷
		String resetRateKey = "email:reset:" + email;
		if (Fc.notNull(redisService.valueOps().get(resetRateKey))) {
			CallcenterAssert.createException(CallcenterError.RateLimit, "重置链接已发送，请 5 分钟后再试");
		}

		R<CoreUserDTO> r = userClient.queryUserByEmail(email, tenantCode);
		if (r.isStatus() && r.getData() != null) {
			//重置凭证只走邮件：随机 token 存 Redis，链接里带 token，响应不回显任何凭证
			String resetToken = IdUtil.fastSimpleUUID();
			redisService.valueOps().set("email:"+r.getData().getId(), resetToken ,5L, TimeUnit.MINUTES);
			redisService.valueOps().set(resetRateKey, "1", 5L, TimeUnit.MINUTES);
			mailHelper.sendHtml(email, "心飞邮件", "点击<a href='"+domain+"/auth/reset-password?token="+resetToken+"'>这里</a>重置密码，五分钟内有效");
			return R.data(new ResetUserVO().setNickName(r.getData().getNickName()));
		}
		return r.isStatus() ? R.fail(EMAIL_NOT_FOUND_USER) : R.fail(r.getMessage());
	}

	@Operation(summary = "忘记密码")
	@PutMapping(value = "/forgetPassword")
	public R<Boolean> forgetPassword(@Parameter(description = "用户ID", required = true) @NotNull(message = "用户ID不可为空") @RequestSingleBody("userId") Long userId,
									 @Parameter(description = "新密码", required = true) @NotBlank(message = "新密码不可为空") @RequestSingleBody("password") String password,
									 @Parameter(description = "发送ID", required = true) @NotBlank(message = "发送ID不可为空") @RequestSingleBody("msgId") String msgLocalId) {
		if (!ParamCache.getBoolean(ParamsConstants.IS_FORGET_PASSWORD,Boolean.FALSE)){
			return R.fail(NOT_OPEN_FORGET_PASSWORD);
		}

		String msgId = redisService.valueOps(String.class).get("email:"+userId);
		CallcenterAssert.isTrue(Fc.isNotBlank(msgId), CallcenterError.Business, LINK_EXPIRE);
		if (!Fc.equalsValue(msgId, msgLocalId)) {
			//校验失败记次数，超过 5 次直接作废本次链接，防离线爆破
			Long tries = redisService.valueOps().increment("email:try:"+userId, 1L);
			redisService.expire("email:try:"+userId, 5L, TimeUnit.MINUTES);
			if (Fc.notNull(tries) && tries > 5) {
				redisService.delete("email:"+userId);
				CallcenterAssert.createException(CallcenterError.RateLimit);
			}
			CallcenterAssert.createException(CallcenterError.Business, PASSWORD_RESET_DEVICE);
		}
		//成功即失效，避免同一个凭证重放
		redisService.delete("email:"+userId);
		redisService.delete("email:try:"+userId);

		return userClient.updatePasswordById(userId, password);
	}

    @Operation(summary = "用户注册")
    @PostMapping(value = "/register")
    public R<Long> register(@Validated @RequestBody CoreUserDTO coreUser) {

        if (!ParamCache.getBoolean(ParamsConstants.IS_REGISTER,Boolean.FALSE)){
            return R.fail(NOT_OPEN_REGISTER);
        }

        if (tenantProperties.getEnable()){
            CallcenterAssert.notEmpty(coreUser.getTenantCode(),CallcenterError.Arg,TENANT_CODE_NOT_NULL);
        }
        coreUser.setUserType(UserTypeEnum.USER_TYPE_GENERAL.getValue());

		CoreUserDTO user = UserCache.getUserByLoginId(coreUser.getLoginId(), coreUser.getTenantCode());
        if (Fc.notNull(user)){
            return R.fail(USER_EXIST);
        }

        coreUser.setRoleIds(Collections.singletonList(ParamCache.getLong(ParamsConstants.REGISTER_ROLE_ID)));
        return userClient.saveUser(coreUser);
    }

}
