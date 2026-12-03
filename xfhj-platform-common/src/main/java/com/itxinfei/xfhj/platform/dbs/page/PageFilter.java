package com.itxinfei.xfhj.platform.dbs.page;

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
import com.itxinfei.xfhj.platform.dbs.config.properties.MybatisProperties;
import com.itxinfei.xfhj.platform.util.Fc;

import java.io.IOException;

/**
 * 分页过滤器
 * <p>
 * 由 jpower top.jpower.core.dbs.page.PageFilter 内化而来：写入 platform 版
 * {@link PaginationContext}，避免与 jpower 自带的 PageFilter 各写一份
 * ThreadLocal 导致分页参数读不到（pageNumber 恒为 0）。
 *
 * @author mr.g
 */
@Order(10)
@RequiredArgsConstructor
public class PageFilter implements Filter {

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
            e.printStackTrace();
        }
        return pageNum;
    }

    /**
     * 设置默认每页大小
     */
    protected int getPageSize(HttpServletRequest request) {
        // 默认每页10条记录
        int pageSize = 10;
        try {
            String pageSizes = request.getParameter("pageSize");
            if (StrUtil.isNumeric(pageSizes)) {
                pageSize = Integer.parseInt(pageSizes);
            }
        } catch (NumberFormatException e) {
            e.printStackTrace();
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
