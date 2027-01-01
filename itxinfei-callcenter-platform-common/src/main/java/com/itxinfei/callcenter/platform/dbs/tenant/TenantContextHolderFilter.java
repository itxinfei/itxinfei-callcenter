package com.itxinfei.callcenter.platform.dbs.tenant;

import cn.hutool.core.util.StrUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.GenericFilterBean;
import com.itxinfei.callcenter.platform.util.user.UserConfig;
import com.itxinfei.callcenter.platform.util.user.model.UserDto;

import java.util.Optional;

/**
 * 租户上下文过滤器
 *
 * <p>只负责从登录上下文写入 tenantCode / tenantSkip / 已认证标记；路径级策略查 {@link TenantPathPolicy}（DEC-04）。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TenantContextHolderFilter extends GenericFilterBean {

    private final UserConfig userConfig;

    @Override
    @SneakyThrows
    public void doFilter(ServletRequest servletRequest, ServletResponse servletResponse, FilterChain filterChain) {
        HttpServletRequest request = (HttpServletRequest) servletRequest;
        HttpServletResponse response = (HttpServletResponse) servletResponse;

        UserDto userDto = Optional.ofNullable(userConfig.queryUser()).orElse(new UserDto());

        //仅已登录用户的请求启用「空租户即按无租户处理」；
        //匿名接口（登录、录音回传等）与定时任务/ MQ 等非请求线程保持原有「空租户不过滤」语义，由 DAO 自身条件约束
        if (null != userDto.getUserId()) {
            TenantContextHolder.markAuthenticated();
        }

        String tenantCode = userDto.getTenantCode();

        log.debug("获取的租户ID为:{}", tenantCode);

        // 超级用户不需要租户过滤
        if (userDto.isRoot()) {
            TenantContextHolder.setTenantSkip();
        }

        if (StrUtil.isNotBlank(tenantCode)) {
            TenantContextHolder.setTenantCode(tenantCode);
        } else {
            TenantContextHolder.setTenantCode(null);
        }
        try {
            filterChain.doFilter(request, response);
        } finally {
            TenantContextHolder.clear();
        }
    }

}
