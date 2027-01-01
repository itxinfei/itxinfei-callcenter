package com.itxinfei.callcenter.platform.dbs.support;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.util.StringUtil;
import lombok.extern.slf4j.Slf4j;

import java.util.Map;
import java.util.regex.Pattern;

/**
 * SQL条件构造器
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
class SqlWrapper {

    /**
     * 合法列名格式：字母开头的标识符，可选带一个表前缀（u.name / a.id）。
     * 只有命中该格式的列名才允许进入 SQL，其余一律丢弃条件，避免请求参数当列名造成的注入。
     */
    private final static Pattern SAFE_COLUMN = Pattern.compile("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)*$");

    /**
     * 条件构造器
     *
     * @param wrapper   查询包装类
     * @param query     查询字段
     */
    static void buildCondition(QueryWrapper wrapper, Map<String, Object> query) {
        if (Fc.isEmpty(query)) {
            return;
        }
        query.forEach((k, v) -> {
            if (Fc.hasEmpty(k, v)) {
                return;
            }

            WrapperKeyword keyword = getKeyword(k);

            String column = filter(keyword.getColumn(k));
            if (Fc.isBlank(column)){
                keyword = WrapperKeyword.IGNORE;
            }

            switch (keyword) {
                case EQ:
                case DATE_EQ:
                    wrapper.eq(column, v);
                    break;
                case NOT_EQ:
                    wrapper.ne(column, v);
                    break;
                case LIKE:
                    wrapper.like(column, v);
                    break;
                case LEFT_LIKE:
                    wrapper.likeLeft(column, v);
                    break;
                case RIGHT_LIKE:
                    wrapper.likeRight(column, v);
                    break;
                case NOT_LIKE:
                    wrapper.notLike(column, v);
                    break;
                case GT:
                case DATE_GT:
                    wrapper.gt(column, v);
                    break;
                case LT:
                case DATE_LT:
                    wrapper.lt(column, v);
                    break;
                case GE:
                case DATE_GE:
                    wrapper.ge(column, v);
                    break;
                case LE:
                case DATE_LE:
                    wrapper.le(column, v);
                    break;
                case IS_NULL:
                    wrapper.isNull(column);
                    break;
                case NOT_NULL:
                    wrapper.isNotNull(column);
                    break;
                case IN:
                    wrapper.in(column, Fc.toIntList(String.valueOf(v)));
                    break;
                case IGNORE:
                default:
                    wrapper.eq(column, v, false);
                    break;
            }
        });
    }

    /**
     * 获取数据库字段
     *
     * @param column  字段名
     * @return String
     */
    private static WrapperKeyword getKeyword(String column) {

        for (WrapperKeyword keyword : WrapperKeyword.values()){
            if (StringUtil.endWith(column,keyword.getSuffixKeyword())){
                return keyword;
            }
        }

        return WrapperKeyword.LIKE;
    }

    /**
     * 安全校验
     *
     * @param param 关键字
     * @return string
     */
    private static String filter(String param) {
        if (Fc.isBlank(param)) {
            return null;
        }

        param = StringUtil.cleanBlank(param);

        if (!SAFE_COLUMN.matcher(param).matches()) {
            log.warn("非法查询列名已忽略，param：{}", param);
            return null;
        }

        return param;
    }

}

