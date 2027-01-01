package com.itxinfei.callcenter.aster.dbs.dao.webhook;

import com.itxinfei.callcenter.aster.dbs.dao.webhook.mapper.WebhookLogMapper;
import com.itxinfei.callcenter.aster.dbs.entity.webhook.WebhookLogDO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;

/**
 * Webhook 投递记录 DAO
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class WebhookLogDao extends CallcenterCrudService<WebhookLogMapper, WebhookLogDO> {
}
