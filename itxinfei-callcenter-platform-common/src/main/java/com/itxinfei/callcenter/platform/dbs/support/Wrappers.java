package com.itxinfei.callcenter.platform.dbs.support;

import cn.hutool.core.collection.ListUtil;
import com.mybatisflex.core.query.CPI;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.util.LambdaGetter;
import com.itxinfei.callcenter.platform.dbs.page.PaginationContext;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 扩展QueryWrapper
 *
 * @author itxinfei（心飞为你飞）
 */
public class Wrappers {

	public final static List<String> EXCLUDE = ListUtil.of("pageNum", "pageSize", "asc", "desc", "tenantCode");

    public static QueryWrapper getQueryWrapper() {
        QueryWrapper wrapper = QueryWrapper.create();
        CPI.setOrderBys(wrapper, PaginationContext.orderBy());
        return wrapper;
    }

    public static <T> QueryWrapper getQueryWrapper(T entity) {
        QueryWrapper wrapper = QueryWrapper.create(entity);
        CPI.setOrderBys(wrapper, PaginationContext.orderBy());
        return wrapper;
    }

    public static QueryWrapper getQueryWrapper(Map<String, Object> query) {
        if (Fc.isEmpty(query)) {
            return QueryWrapper.create();
        }
        return getQueryWrapper(query, EXCLUDE);
    }

	public static QueryWrapper getQueryWrapper(Map<String, Object> query, String prefix) {
        if (Fc.isEmpty(query)) {
            return QueryWrapper.create();
        }
		Map<String, Object> newMap = new HashMap<>();
		query.forEach((key, value) -> {
			if (!EXCLUDE.contains(key)) {
				newMap.put(prefix+"."+key, value);
			}
		});
		return getQueryWrapper(newMap, EXCLUDE);
	}

    public static QueryWrapper getQueryWrapper(Map<String, Object> query, List<String> exclude) {
        // 原实现直接删除入参里的分页/排序键，会污染调用方的 Map（不可变 Map 直接抛 UnsupportedOperationException）
        Map<String, Object> params = new HashMap<>(query);
        exclude.forEach(params::remove);
        QueryWrapper qw = QueryWrapper.create();
        CPI.setOrderBys(qw, PaginationContext.orderBy());
        SqlWrapper.buildCondition(qw, params);
        return qw;
    }

    public static TreeWrapper getTreeWrapper(String id, String parentId) {
        TreeWrapper wrapper = new TreeWrapper(id,parentId);
        CPI.setOrderBys(wrapper, PaginationContext.orderBy());
        return wrapper;
    }

    public static <T> TreeWrapper getTreeWrapper(LambdaGetter<T> id, LambdaGetter<T> parentId) {
        TreeWrapper wrapper = new TreeWrapper(id, parentId);
        CPI.setOrderBys(wrapper, PaginationContext.orderBy());
        return wrapper;
    }
}

