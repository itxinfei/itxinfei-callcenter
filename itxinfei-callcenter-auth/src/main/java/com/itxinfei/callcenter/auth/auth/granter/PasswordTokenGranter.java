package com.itxinfei.callcenter.auth.auth.granter;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.platform.exception.throwable.BusinessException;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.auth.auth.AuthUserInfo;
import com.itxinfei.callcenter.auth.auth.TokenGranter;
import com.itxinfei.callcenter.auth.dto.TokenParameter;
import com.itxinfei.callcenter.auth.utils.TokenUtil;
import com.itxinfei.callcenter.user.api.cache.UserCache;
import com.itxinfei.callcenter.user.api.dto.CoreUserDTO;
import com.itxinfei.callcenter.user.api.dto.ValidatePasswordDTO;
import com.itxinfei.callcenter.user.api.feign.UserClient;

import java.util.concurrent.TimeUnit;

import static com.itxinfei.callcenter.auth.auth.granter.PasswordTokenGranter.GRANT_TYPE;


/**
 * 密码登录默认实现类。
 *
 * <p>叠加账号级失败计数（SEC-09）：同一账号在统计窗口内失败达到阈值后，要求改用验证码登录
 * （grant_type=captcha 通道复用 {@code /auth/captcha} 出图），不做硬锁定——避免攻击者用错密码把正常账号锁死。
 * 已通过验证码校验的请求不再拦截，但仍照常计数；登录成功即清零。</p>
 *
 * @author itxinfei（心飞为你飞）
 **/
@Component(GRANT_TYPE)
@RequiredArgsConstructor
public class PasswordTokenGranter implements TokenGranter {

	public static final String GRANT_TYPE = "password";

	/** 登录失败计数 key：login:fail:{tenantCode}:{account}，随窗口到期自动清零 */
	private static final String FAIL_KEY_PREFIX = "login:fail:";

	@Autowired(required = false)
	private AuthUserInfo authUserInfo;
	private final UserClient userClient;

	/**
	 * 失败计数只用字符串版模板：INCR 写入的是字符串，若用 Kryo 序列化的 {@code RedisTemplate<String,Object>}
	 * 读回会按 class ID 反序列化直接抛 KryoException；计数器与业务缓存的序列化口径必须分开。
	 */
	private final StringRedisTemplate stringRedisTemplate;

	/** 失败次数阈值（<=0 视为关闭），与 itxinfei-callcenter.auth.login-fail-threshold 对齐 */
	@Value("${itxinfei-callcenter.auth.login-fail-threshold:5}")
	private int loginFailThreshold;

	/** 失败计数统计窗口（分钟） */
	@Value("${itxinfei-callcenter.auth.login-fail-window-minutes:15}")
	private long loginFailWindowMinutes;

	@Override
	public CoreUserDTO grant(TokenParameter tokenParameter) {
		String account = tokenParameter.getLoginId();
		String password = tokenParameter.getPassWord();
		String tenantCode = tokenParameter.getTenantCode();
		if (Fc.isNoneBlank(account, password)) {
			String failKey = FAIL_KEY_PREFIX + Fc.toStr(tenantCode) + ":" + account;
			boolean captchaVerified = Fc.isNoneBlank(tokenParameter.getCaptchaKey(), tokenParameter.getCaptchaCode());
			// 已走验证码通道（CaptchaTokenGranter 已校验过图形码）不再拦截，防止"必须验证码才能登录、而验证码通道又调本方法"的死锁
			if (!captchaVerified && isBlocked(failKey)) {
				throw new BusinessException(TokenUtil.LOGIN_RETRY_LIMIT);
			}
			CoreUserDTO user = authenticate(tokenParameter, account, password, tenantCode);
			if (user != null && Fc.notNull(user.getId())) {
				stringRedisTemplate.delete(failKey);
				return user;
			}
			countFailure(failKey);
		}
		return null;
	}

	private CoreUserDTO authenticate(TokenParameter tokenParameter, String account, String password, String tenantCode) {
		if (!Fc.isNull(authUserInfo)) {
			return authUserInfo.getPasswordUserInfo(tokenParameter);
		}
		if (userClient.validatePassword(new ValidatePasswordDTO().setPassword(password).setAccount(account).setTenantCode(tenantCode))
				.getData()) {
			return UserCache.getUserByLoginId(account, tenantCode);
		}
		return null;
	}

	/** 是否已达失败阈值（threshold<=0 视为功能关闭，便于回退） */
	private boolean isBlocked(String failKey) {
		int threshold = threshold();
		if (threshold <= 0) {
			return false;
		}
		String value = stringRedisTemplate.opsForValue().get(failKey);
		return toLong(value) >= threshold;
	}

	private long toLong(String value) {
		if (Fc.isBlank(value)) {
			return 0L;
		}
		try {
			return Long.parseLong(value.trim());
		} catch (NumberFormatException e) {
			// key 只由本系统写入，出现非数字说明被外部改动，按未达阈值放行
			return 0L;
		}
	}

	private void countFailure(String failKey) {
		if (threshold() <= 0) {
			return;
		}
		Long fails = stringRedisTemplate.opsForValue().increment(failKey, 1L);
		// 仅在首次自增时设置窗口，保证 TTL 从第一次失败起算而不是每次刷新
		if (Fc.notNull(fails) && fails == 1L) {
			stringRedisTemplate.expire(failKey, windowMinutes(), TimeUnit.MINUTES);
		}
	}

	private int threshold() {
		return loginFailThreshold;
	}

	private long windowMinutes() {
		return loginFailWindowMinutes > 0 ? loginFailWindowMinutes : 15L;
	}

}
