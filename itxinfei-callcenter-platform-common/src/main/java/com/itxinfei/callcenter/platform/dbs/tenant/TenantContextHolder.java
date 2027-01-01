package com.itxinfei.callcenter.platform.dbs.tenant;

import com.alibaba.ttl.TransmittableThreadLocal;
import lombok.experimental.UtilityClass;

/**
 * 租户工具类
 *
 * @author itxinfei（心飞为你飞）
 */
@UtilityClass
public class TenantContextHolder {

	private final ThreadLocal<String> THREAD_LOCAL_TENANT = new TransmittableThreadLocal<>();

	private final ThreadLocal<Boolean> THREAD_LOCAL_TENANT_SKIP_FLAG = new TransmittableThreadLocal<>();

	/**
	 * 当前线程是否处于「已认证请求」上下文。
	 * 只有带有效令牌、但解析不出租户的请求才允许按无租户处理；匿名接口（登录/录音回传等）与
	 * 定时任务、MQ 消费等非请求线程保持原有「空租户不过滤」语义，由 DAO 自身条件约束。
	 */
	private final ThreadLocal<Boolean> THREAD_LOCAL_CONTEXT_READY = new TransmittableThreadLocal<>();

	/**
	 * TTL 设置租户ID<br/>
	 * <b>谨慎使用此方法,避免嵌套调用。尽量使用 {@code TenantBroker} </b>
	 * @param tenantCode
	 * @see TenantBroker
	 */
	public void setTenantCode(String tenantCode) {
		THREAD_LOCAL_TENANT.set(tenantCode);
	}

	/**
	 * 设置是否过滤的标识
	 */
	public void setTenantSkip() {
		THREAD_LOCAL_TENANT_SKIP_FLAG.set(Boolean.TRUE);
	}

	/**
	 * 清除当前线程的租户跳过标记
	 */
	public void unsetTenantSkip() {
		THREAD_LOCAL_TENANT_SKIP_FLAG.remove();
	}

	/**
	 * 获取TTL中的租户ID
	 * @return
	 */
	public String getTenantCode() {
		return THREAD_LOCAL_TENANT.get();
	}

	/**
	 * 获取是否跳过租户过滤的标识
	 * @return
	 */
	public Boolean getTenantSkip() {
		return THREAD_LOCAL_TENANT_SKIP_FLAG.get() != null && THREAD_LOCAL_TENANT_SKIP_FLAG.get();
	}

	/**
	 * 标记当前线程已进入已认证请求上下文（仅登录用户调用，由 {@code TenantContextHolderFilter} 触发）
	 */
	public void markAuthenticated() {
		THREAD_LOCAL_CONTEXT_READY.set(Boolean.TRUE);
	}

	/**
	 * 当前线程是否处于已认证请求上下文
	 */
	public boolean isAuthenticatedRequest() {
		return Boolean.TRUE.equals(THREAD_LOCAL_CONTEXT_READY.get());
	}

	public void clear() {
		THREAD_LOCAL_TENANT.remove();
		THREAD_LOCAL_TENANT_SKIP_FLAG.remove();
		THREAD_LOCAL_CONTEXT_READY.remove();
	}

}
