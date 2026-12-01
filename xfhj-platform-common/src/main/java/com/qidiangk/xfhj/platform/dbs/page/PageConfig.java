package com.qidiangk.xfhj.platform.dbs.page;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 分页过滤器注册
 * <p>
 * 由 jpower top.jpower.core.dbs.page.PageConfig 内化而来，注册 platform 版
 * {@link PageFilter}。
 *
 * @author mr.g
 */
@Configuration
public class PageConfig {

    /**
     * bean 名不能叫 pageFilter：jpower 的 top.jpower.core.dbs.page.PageConfig 也声明了同名
     * bean，二者会互相覆盖导致只有 jpower 版生效（写 jpower 自己的 ThreadLocal）。
     * 这里用独立名字，让两个过滤器并存，由 platform 版写入 platform PaginationContext。
     */
    @Bean
    public PageFilter xfhjPageFilter() {
        return new PageFilter();
    }
}
