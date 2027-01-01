package com.itxinfei.callcenter.aster.dbs.dao.webhook;

import cn.hutool.core.util.StrUtil;
import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.aster.constants.WebhookEventEnum;
import com.itxinfei.callcenter.aster.dbs.dao.webhook.mapper.WebhookMapper;
import com.itxinfei.callcenter.aster.dbs.entity.webhook.WebhookDO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;

import java.util.List;

/**
 * Webhook 订阅 DAO
 *
 * <p>事件列表统一存成 {@code ,queue.join,call.hangup,} 这种首尾带逗号的形式，
 * 匹配时用 {@code LIKE '%,事件名,%'}，避免 {@code queue.join} 命中 {@code queue.joinx} 这类误匹配。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class WebhookDao extends CallcenterCrudService<WebhookMapper, WebhookDO> {

    /**
     * 把事件编码列表归一化成 {@code ,a,b,c,}；空表示订阅全部事件
     */
    public static String normalizeEvents(String events) {
        String[] valid = WebhookEventEnum.parse(events);
        if (valid.length == 0) {
            return "";
        }
        return "," + String.join(",", valid) + ",";
    }

    /**
     * 某租户下对指定事件启用了的订阅。
     *
     * @param event 事件编码，为空时取全部启用订阅
     */
    public List<WebhookDO> listEnabled(String event) {
        QueryWrapper wrapper = QueryWrapper.create()
                .eq(WebhookDO::getEnabled, 1)
                .and((java.util.function.Consumer<QueryWrapper>) query -> query
                        .isNull(WebhookDO::getEvents)
                        .or((java.util.function.Consumer<QueryWrapper>) q1 ->
                                q1.eq(WebhookDO::getEvents, ""))
                        .or((java.util.function.Consumer<QueryWrapper>) q2 ->
                                q2.like(WebhookDO::getEvents, wrapEvent(event))));
        return getMapper().selectListByQuery(wrapper);
    }

    private String wrapEvent(String event) {
        if (StrUtil.isBlank(event)) {
            return "";
        }
        return "," + event.trim() + ",";
    }
}
