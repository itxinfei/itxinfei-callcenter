package com.itxinfei.callcenter.aster.service.impl;

import cn.hutool.core.util.StrUtil;
import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.aster.constants.WebhookEventEnum;
import com.itxinfei.callcenter.aster.dbs.dao.webhook.WebhookDao;
import com.mybatisflex.core.update.UpdateWrapper;
import com.itxinfei.callcenter.aster.dbs.dao.webhook.WebhookLogDao;
import com.itxinfei.callcenter.aster.dbs.dao.webhook.mapper.WebhookMapper;
import com.itxinfei.callcenter.aster.dbs.entity.webhook.WebhookDO;
import com.itxinfei.callcenter.aster.dbs.entity.webhook.WebhookLogDO;
import com.itxinfei.callcenter.aster.pojo.vo.webhook.WebhookLogVO;
import com.itxinfei.callcenter.aster.pojo.vo.webhook.WebhookQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.webhook.WebhookSaveVO;
import com.itxinfei.callcenter.aster.pojo.vo.webhook.WebhookVO;
import com.itxinfei.callcenter.aster.pojo.vo.webhook.WebhookTestVO;
import com.itxinfei.callcenter.aster.pojo.vo.webhook.WebhookTestResultVO;
import com.itxinfei.callcenter.aster.service.IWebhookService;
import com.itxinfei.callcenter.aster.service.support.WebhookDispatcher;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.itxinfei.callcenter.platform.dbs.page.PaginationContext;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Webhook 订阅服务实现。
 *
 * @author itxinfei（心飞为你飞）
 */
@Service
@RequiredArgsConstructor
public class WebhookServiceImpl extends BaseServiceImpl<WebhookMapper, WebhookDO>
        implements IWebhookService {

    private final WebhookDao webhookDao;
    private final WebhookLogDao webhookLogDao;
    private final WebhookDispatcher webhookDispatcher;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(WebhookSaveVO vo) {
        CallcenterAssert.notNull(vo, CallcenterError.Business, "订阅配置不能为空");
        String url = checkUrl(vo.getUrl());
        WebhookDO entity = new WebhookDO()
                .setName(StrUtil.trim(vo.getName()))
                .setUrl(url)
                .setSecret(StrUtil.trimToNull(vo.getSecret()))
                .setEvents(WebhookDao.normalizeEvents(joinEvents(vo.getEvents())))
                .setEnabled(Fc.toInt(vo.getEnabled(), 1))
                .setRemark(StrUtil.trimToNull(vo.getRemark()));
        return save(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean update(WebhookSaveVO vo) {
        CallcenterAssert.notNull(vo, CallcenterError.Business, "订阅配置不能为空");
        CallcenterAssert.notNull(vo.getId(), CallcenterError.Business, "订阅ID不能为空");
        String url = checkUrl(vo.getUrl());
        WebhookDO exists = getById(vo.getId());
        CallcenterAssert.notNull(exists, CallcenterError.Business, "订阅不存在");
        return getMapper().updateByQuery(UpdateWrapper.of(WebhookDO.class)
                        .set(WebhookDO::getName, StrUtil.trim(vo.getName()))
                        .set(WebhookDO::getUrl, url)
                        .set(WebhookDO::getSecret, StrUtil.trimToNull(vo.getSecret()))
                        .set(WebhookDO::getEvents, WebhookDao.normalizeEvents(joinEvents(vo.getEvents())))
                        .set(WebhookDO::getEnabled, Fc.toInt(vo.getEnabled(), 1))
                        .set(WebhookDO::getRemark, StrUtil.trimToNull(vo.getRemark()))
                        .toEntity(),
                Wrappers.getQueryWrapper().eq(WebhookDO::getId, vo.getId())) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        CallcenterAssert.notNull(getById(id), CallcenterError.Business, "订阅不存在");
        return removeById(id);
    }

    @Override
    public WebhookVO detail(Long id) {
        WebhookDO entity = getById(id);
        CallcenterAssert.notNull(entity, CallcenterError.Business, "订阅不存在");
        return toVO(entity);
    }

    @Override
    public Pg<WebhookVO> page(WebhookQueryVO query) {
        QueryWrapper wrapper = QueryWrapper.create()
                .like(WebhookDO::getName, StrUtil.trimToNull(query.getName()), StrUtil.isNotBlank(query.getName()))
                .like(WebhookDO::getUrl, StrUtil.trimToNull(query.getUrl()), StrUtil.isNotBlank(query.getUrl()))
                .eq(WebhookDO::getEnabled, query.getEnabled(), !Fc.isNull(query.getEnabled()))
                .orderBy(WebhookDO::getCreateTime, false);
        Pg<WebhookDO> pg = getMapper().pageAs(PaginationContext.page(), wrapper, WebhookDO.class);
        return Pg.of(pg.getTotal(), pg.getList().stream().map(this::toVO).toList());
    }

    @Override
    public Pg<WebhookLogVO> logPage(Long webhookId, String eventType, Boolean success) {
        QueryWrapper wrapper = QueryWrapper.create()
                .eq(WebhookLogDO::getWebhookId, webhookId, !Fc.isNull(webhookId))
                .eq(WebhookLogDO::getEventType, StrUtil.trimToNull(eventType), StrUtil.isNotBlank(eventType))
                .eq(WebhookLogDO::getSuccess, success, !Fc.isNull(success))
                .orderBy(WebhookLogDO::getCreateTime, false);
        Pg<WebhookLogDO> pg = webhookLogDao.getMapper()
                .pageAs(PaginationContext.page(), wrapper, WebhookLogDO.class);
        List<WebhookLogVO> list = pg.getList().stream().map(this::toLogVO).toList();
        return Pg.of(pg.getTotal(), list);
    }

    /**
     * DO → 订阅 VO：只带页面字段，基类内部字段（tenantCode/createOrg/createUser/updateTime/
     * params 等）不出网。secret 保持写侧-only（{@code WebhookVO} 上的 {@code @JsonProperty}），
     * 编辑表单不回显明文，留空表示不改原密钥。
     */
    private WebhookVO toVO(WebhookDO entity) {
        WebhookVO vo = new WebhookVO();
        vo.setId(entity.getId());
        vo.setName(entity.getName());
        vo.setUrl(entity.getUrl());
        vo.setSecret(entity.getSecret());
        vo.setEvents(entity.getEvents());
        vo.setEnabled(entity.getEnabled());
        vo.setRemark(entity.getRemark());
        vo.setCreateTime(entity.getCreateTime());
        return vo;
    }

    /** DO → 投递记录 VO：报文与对端响应是排障必需，保留；基类内部字段不出网 */
    private WebhookLogVO toLogVO(WebhookLogDO entity) {
        WebhookLogVO vo = new WebhookLogVO();
        vo.setId(entity.getId());
        vo.setWebhookId(entity.getWebhookId());
        vo.setEventType(entity.getEventType());
        vo.setDeliveryId(entity.getDeliveryId());
        vo.setPayload(entity.getPayload());
        vo.setStatusCode(entity.getStatusCode());
        vo.setSuccess(entity.getSuccess());
        vo.setResponseText(entity.getResponseText());
        vo.setCostMs(entity.getCostMs());
        vo.setCreateTime(entity.getCreateTime());
        return vo;
    }

    @Override
    public WebhookTestResultVO test(WebhookTestVO vo) {
        CallcenterAssert.notNull(vo, CallcenterError.Business, "测试参数不能为空");
        String url = checkUrl(vo.getUrl());
        WebhookDispatcher.DeliveryOutcome outcome = webhookDispatcher.testDelivery(
                url, StrUtil.trimToNull(vo.getSecret()),
                StrUtil.blankToDefault(StrUtil.trimToNull(vo.getEvent()), "test"));
        WebhookTestResultVO result = new WebhookTestResultVO();
        result.setSuccess(outcome.success());
        result.setStatusCode(outcome.statusCode());
        result.setMessage(outcome.message());
        result.setCostMs(outcome.costMs());
        return result;
    }

    @Override
    public boolean retry(Long logId) {
        CallcenterAssert.notNull(logId, CallcenterError.Business, "投递记录ID不能为空");
        return webhookDispatcher.retry(logId);
    }

    /**
     * 地址安全校验：在 {@link WebhookUrlValidator} 里统一做，含协议白名单与 SSRF 拦截
     * （拒回环、私网段、链路本地与云元数据地址）。保存期先拦一次，避免脏地址入库后每次投递才被拒。
     */
    private String checkUrl(String raw) {
        String url = StrUtil.trim(raw);
        CallcenterAssert.notEmpty(url, CallcenterError.Business, "推送地址不能为空");
        String blocked = webhookDispatcher.checkUrl(url);
        CallcenterAssert.isTrue(blocked == null, CallcenterError.Business,
                StrUtil.blankToDefault(blocked, "推送地址不合法"));
        return url;
    }

    /**
     * 把事件列表拼成逗号串，顺手挑出非法编码；全部为空表示订阅全部事件。
     */
    private String joinEvents(List<String> events) {
        if (events == null || events.isEmpty()) {
            return "";
        }
        List<String> invalid = new ArrayList<>();
        List<String> valid = new ArrayList<>();
        for (String event : events) {
            String value = StrUtil.trimToNull(event);
            if (value == null) {
                continue;
            }
            if (WebhookEventEnum.isValid(value)) {
                valid.add(value);
            } else {
                invalid.add(value);
            }
        }
        CallcenterAssert.isTrue(invalid.isEmpty(), CallcenterError.Business,
                "事件编码不合法：" + invalid.stream().collect(Collectors.joining("、")));
        return String.join(",", valid);
    }
}
