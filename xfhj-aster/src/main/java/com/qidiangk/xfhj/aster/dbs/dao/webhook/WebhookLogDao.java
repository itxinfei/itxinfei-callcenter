package com.qidiangk.xfhj.aster.dbs.dao.webhook;

import com.qidiangk.xfhj.aster.dbs.dao.webhook.mapper.WebhookLogMapper;
import com.qidiangk.xfhj.aster.dbs.entity.webhook.WebhookLogDO;
import org.springframework.stereotype.Repository;
import com.qidiangk.xfhj.platform.dbs.service.JpowerServiceImpl;

/**
 * Webhook 投递记录 DAO
 *
 * @author 心飞
 */
@Repository
public class WebhookLogDao extends JpowerServiceImpl<WebhookLogMapper, WebhookLogDO> {
}
