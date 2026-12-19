package com.itxinfei.callcenter.platform.dbs.support;

import com.mybatisflex.core.paginate.Page;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.BeanUtil;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Dao 层转换约定：实体与 VO/BO 互转、分页结果转换。
 * <p>
 * 由 jpower {@code com.itxinfei.callcenter.platform.dbs.support.BaseDaoWrapper} 内化而来，方法签名一致。
 *
 * @author itxinfei
 */
public interface BaseDaoWrapper<T> {

    default <V> V convert(T entity, Class<V> targetClass, Consumer<V> postProcessor) {
        if (entity == null) {
            return null;
        }
        V v = BeanUtil.copyProperties(entity, targetClass);
        if (postProcessor != null && v != null) {
            postProcessor.accept(v);
        }
        return v;
    }

    default <V> List<V> listConvert(List<T> list, Class<V> targetClass, Consumer<V> postProcessor) {
        return list.stream()
                .filter(Objects::nonNull)
                .map(e -> convert(e, targetClass, postProcessor))
                .collect(Collectors.toList());
    }

    default <V> Pg<V> pageConvert(Page<T> page, Class<V> targetClass, Consumer<V> postProcessor) {
        List<V> list = listConvert(page.getRecords(), targetClass, postProcessor);
        return Pg.of(page.getTotalRow(), list);
    }

    default <V> V convert(V entity, Consumer<V> postProcessor) {
        if (entity == null) {
            return null;
        }
        if (postProcessor != null) {
            postProcessor.accept(entity);
        }
        return entity;
    }

    default <V> List<V> listConvert(List<V> list, Consumer<V> postProcessor) {
        return list.stream()
                .filter(Objects::nonNull)
                .map(e -> convert(e, postProcessor))
                .collect(Collectors.toList());
    }

    default <V> Pg<V> pageConvert(Page<V> page, Consumer<V> postProcessor) {
        List<V> list = listConvert(page.getRecords(), postProcessor);
        return Pg.of(page.getTotalRow(), list);
    }

    default <V> Pg<V> pageConvert(Pg<V> page, Consumer<V> postProcessor) {
        List<V> list = listConvert(page.getList(), postProcessor);
        return Pg.of(page.getTotal(), list);
    }
}
