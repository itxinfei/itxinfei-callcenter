package com.itxinfei.callcenter.platform.dbs.config.interceptor;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.executor.statement.StatementHandler;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;
import org.springframework.util.AntPathMatcher;
import com.itxinfei.callcenter.platform.dbs.config.interceptor.chain.ChainFilter;
import com.itxinfei.callcenter.platform.dbs.config.interceptor.chain.MybatisInterceptor;
import com.itxinfei.callcenter.platform.dbs.config.properties.DemoProperties;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.util.WebUtil;

import java.sql.Statement;

/**
 * 演示环境拦截器
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@RequiredArgsConstructor
public class DemoInterceptor implements MybatisInterceptor {

    private final DemoProperties properties;
    private final AntPathMatcher antPathMatcher = new AntPathMatcher();

    @Override
    public Object aroundUpdate(ChainFilter chainFilter, final StatementHandler sh, MappedStatement ms, BoundSql boundSql, Statement statement) {

        if (properties.isEnable()){
            HttpServletRequest request = WebUtil.getRequest();

            // 非 Web 请求（定时任务、后台线程等）无请求上下文，按配置决定是否放行
            if (Fc.isNull(request)){
                if (properties.isAllowNonWeb()){
                    return chainFilter.proceed();
                }
                log.warn("拦截到非Web请求操作数据的SQL,演示环境不可操作数据");
                return 0;
            }

            String path = request.getServletPath();

            // 匹配的接口进行放行
            if (Fc.notNull(path) && properties.getSkipUrl().stream().anyMatch(pattern -> antPathMatcher.match(pattern, path))){
                return chainFilter.proceed();
            }

            log.warn("拦截到操作数据得SQL,演示环境不可操作数据");
            return 0;
        }
        return chainFilter.proceed();
    }
}

