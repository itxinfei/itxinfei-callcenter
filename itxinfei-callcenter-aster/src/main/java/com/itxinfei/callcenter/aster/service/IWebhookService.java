package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.dbs.entity.webhook.WebhookDO;
import com.itxinfei.callcenter.aster.dbs.entity.webhook.WebhookLogDO;
import com.itxinfei.callcenter.aster.pojo.vo.webhook.WebhookLogVO;
import com.itxinfei.callcenter.aster.pojo.vo.webhook.WebhookQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.webhook.WebhookSaveVO;
import com.itxinfei.callcenter.aster.pojo.vo.webhook.WebhookVO;
import com.itxinfei.callcenter.aster.pojo.vo.webhook.WebhookTestVO;
import com.itxinfei.callcenter.aster.pojo.vo.webhook.WebhookTestResultVO;
import com.itxinfei.callcenter.platform.rsp.Pg;

/**
 * Webhook 订阅服务
 *
 * @author itxinfei（心飞为你飞）
 */
public interface IWebhookService {

    boolean save(WebhookSaveVO vo);

    boolean update(WebhookSaveVO vo);

    boolean delete(Long id);

    WebhookVO detail(Long id);

    Pg<WebhookVO> page(WebhookQueryVO query);

    /**
     * 投递记录分页，条件可空
     */
    Pg<WebhookLogVO> logPage(Long webhookId, String eventType, Boolean success);

    /**
     * 试推一条测试事件到指定地址
     */
    WebhookTestResultVO test(WebhookTestVO vo);

    /**
     * 重投一条历史投递记录
     */
    boolean retry(Long logId);
}
