package com.itxinfei.xfhj.aster.dbs.dao.webhook;

import com.itxinfei.xfhj.aster.dbs.dao.webhook.mapper.WebhookLogMapper;
import com.itxinfei.xfhj.aster.dbs.entity.webhook.WebhookLogDO;
import org.springframework.stereotype.Repository;
import com.itxinfei.xfhj.platform.dbs.service.JpowerServiceImpl;

/**
 * Webhook 投递记录 DAO
 *
 * @author 心飞
 */
@Repository
public class WebhookLogDao extends JpowerServiceImpl<WebhookLogMapper, WebhookLogDO> {
}
