package com.itxinfei.callcenter.platform.dbs.page;

import cn.hutool.core.util.StrUtil;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import com.itxinfei.callcenter.platform.dbs.config.properties.MybatisProperties;
import com.itxinfei.callcenter.platform.util.Fc;

import java.io.IOException;

/**
 * 分页过滤器
 * <p>
 * 由 jpower top.jpower.core.dbs.page.PageFilter 内化而来：写入 platform 版
 * {@link PaginationContext}，避免与 jpower 自带的 PageFilter 各写一份
 * ThreadLocal 导致分页参数读不到（pageNumber 恒为 0）。
 *
 * @author itxinfei
 */
@Order(10)
@RequiredArgsConstructor
public class PageFilter implements Filter {
private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(PageFilter.class);

    private final MybatisProperties.Page page;

    @Override
    public void destroy() {
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain) throws IOException, ServletException {

        HttpServletRequest httpRequest = (HttpServletRequest) request;

        PaginationContext.setOptimizeCountQuery(page.isOptimizeCountQuery());
        PaginationContext.setPageNum(getPageNum(httpRequest));
        PaginationContext.setPageSize(getPageSize(httpRequest));
        PaginationContext.setAsc(getAsc(httpRequest));
        PaginationContext.setDesc(getDesc(httpRequest));

        try {
            chain.doFilter(request, response);
        } finally {
            PaginationContext.removePageNum();
            PaginationContext.removePageSize();
            PaginationContext.removeOrderBy();
        }
    }

    /**
     * 获得页码
     */
    protected int getPageNum(HttpServletRequest request) {
        int pageNum = 1;
        try {
            String pageNums = request.getParameter("pageNum");
            if (StrUtil.isNumeric(pageNums)) {
                pageNum = Integer.parseInt(pageNums);
            }
        } catch (NumberFormatException e) {
            log.error("分页参数解析失败，回落默认值", e);
        }
        return pageNum;
    }

    /** 单页上限：防止 pageSize=1000000 这类请求把整表拖走 */
    private static final int MAX_PAGE_SIZE = 500;

    /**
     * 设置默认每页大小
     */
    protected int getPageSize(HttpServletRequest request) {
        // 默认每页10条记录
        int pageSize = 10;
        try {
            String pageSizes = request.getParameter("pageSize");
            if (StrUtil.isNumeric(pageSizes)) {
                int parsed = Integer.parseInt(pageSizes);
                // 非法值（≤0）回落默认，合法值封顶
                pageSize = parsed <= 0 ? 10 : Math.min(parsed, MAX_PAGE_SIZE);
            }
        } catch (NumberFormatException e) {
            log.error("分页参数解析失败，回落默认值", e);
        }
        return pageSize;
    }

    /**
     * 获取升序排序方式字段
     */
    protected String getAsc(HttpServletRequest request) {
        String asc = null;
        String ascs = request.getParameter("asc");
        if (Fc.isNotBlank(ascs)) {
            asc = ascs;
        }
        return asc;
    }

    /**
     * 获取降序排序方式字段
     */
    protected String getDesc(HttpServletRequest request) {
        String desc = null;
        String descs = request.getParameter("desc");
        if (Fc.isNotBlank(descs)) {
            desc = descs;
        }
        return desc;
    }

    @Override
    public void init(FilterConfig fConfig) throws ServletException {
    }
}
