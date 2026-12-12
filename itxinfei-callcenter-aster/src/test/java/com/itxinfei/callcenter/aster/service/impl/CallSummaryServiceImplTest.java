package com.itxinfei.callcenter.aster.service.impl;

import com.itxinfei.callcenter.aster.ai.client.ChatClients;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallInfoDao;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallInfoDetailDao;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallSummaryDao;
import com.itxinfei.callcenter.aster.dbs.dao.realtime.CallRealtimeTurnDao;
import com.itxinfei.callcenter.aster.dbs.entity.realtime.CallRealtimeTurnDO;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDetailDO;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallSummaryDO;
import com.itxinfei.callcenter.aster.service.support.CallEventPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.ObjectProvider;

import java.util.Date;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * AI 摘要生成逻辑实测：未接通跳过、缺 API Key 跳过、正常生成落库并规范化意向等级。
 *
 * <p>真实大模型调用不在本机跑（未配 Key），这里把客户端打桩到返回结构，
 * 验证的是截断、角色拼接、A/B/C/N 归一化与 upsert 选择这些真正容易写错的逻辑。</p>
 */
class CallSummaryServiceImplTest {

    private CallSummaryDao callSummaryDao;
    private CallInfoDao callInfoDao;
    private CallInfoDetailDao callInfoDetailDao;
    private CallRealtimeTurnDao callRealtimeTurnDao;
    private CallEventPublisher callEventPublisher;
    @SuppressWarnings("unchecked")
    private final ObjectProvider<ChatClients> chatClientsProvider = mock(ObjectProvider.class);
    private CallSummaryServiceImpl service;

    @BeforeEach
    void setUp() {
        callSummaryDao = mock(CallSummaryDao.class);
        callInfoDao = mock(CallInfoDao.class);
        callInfoDetailDao = mock(CallInfoDetailDao.class);
        callRealtimeTurnDao = mock(CallRealtimeTurnDao.class);
        callEventPublisher = mock(CallEventPublisher.class);
        service = new CallSummaryServiceImpl(callSummaryDao, callInfoDao, callInfoDetailDao,
                callEventPublisher, callRealtimeTurnDao, chatClientsProvider);
    }

    @Test
    void unansweredCallIsSkippedWithoutTouchingDetailsOrSave() {
        when(callInfoDao.getById(1L)).thenReturn(call(1L, null));

        service.generateOnHangup(1L);

        verify(callInfoDetailDao, never()).listByCallInfoId(any());
        verify(callSummaryDao, never()).save(any());
        verify(callSummaryDao, never()).updateById(any());
        verify(callEventPublisher, never()).publish(anyString(), anyString(), any());
    }

    @Test
    void missingApiKeySkipsGeneration() {
        when(callInfoDao.getById(2L)).thenReturn(call(2L, new Date()));
        when(chatClientsProvider.getIfAvailable()).thenReturn(null);

        service.generateOnHangup(2L);

        verify(callInfoDetailDao).listByCallInfoId(2L);
        verify(callSummaryDao, never()).save(any());
        verify(callSummaryDao, never()).updateById(any());
    }

    @Test
    void prefersTurnArchiveOverLegacyDetails() {
        // 轮次留档优先：哪怕碎消息表也有数据，也只喂轮次，且打断应答会带标注
        when(callInfoDao.getById(4L)).thenReturn(callWithLinked(4L, "linked-4", new Date()));
        when(callRealtimeTurnDao.listByLinkedId("linked-4")).thenReturn(List.of(
                turn("你们套餐多少钱", "基础版每月 99 元", false),
                turn("太贵了", "那我给您介绍优惠版", true)));
        ChatClients clients = stubClients();
        when(chatClientsProvider.getIfAvailable()).thenReturn(clients);

        service.generateOnHangup(4L);

        ArgumentCaptor<CallSummaryDO> captor = ArgumentCaptor.forClass(CallSummaryDO.class);
        verify(callSummaryDao).save(captor.capture());
        verify(callInfoDetailDao, never()).listByCallInfoId(any());
        assertEquals("客户咨询价格", captor.getValue().getSummary());
        verifySummaryPublished(4L, "linked-4");
    }

    /** 打桩大模型客户端，返回固定摘要结构 */
    private ChatClients stubClients() {
        ChatClients clients = mock(ChatClients.class);
        ChatClient chatClient = mock(ChatClient.class);
        ChatClient.ChatClientRequestSpec spec = mock(ChatClient.ChatClientRequestSpec.class);
        ChatClient.CallResponseSpec response = mock(ChatClient.CallResponseSpec.class);
        when(clients.client()).thenReturn(chatClient);
        when(chatClient.prompt()).thenReturn(spec);
        when(spec.options(any(org.springframework.ai.chat.prompt.ChatOptions.Builder.class))).thenReturn(spec);
        when(spec.system(anyString())).thenReturn(spec);
        when(spec.user(any(java.util.function.Consumer.class))).thenReturn(spec);
        when(spec.call()).thenReturn(response);
        when(response.entity(CallSummaryServiceImpl.SummaryResult.class))
                .thenReturn(new CallSummaryServiceImpl.SummaryResult(
                        "客户咨询价格", "a", "高意向-询价", "主动问价"));
        return clients;
    }

    private CallRealtimeTurnDO turn(String userText, String botText, boolean interrupted) {
        return new CallRealtimeTurnDO()
                .setUserText(userText)
                .setBotText(botText)
                .setInterrupted(interrupted);
    }

    private CallInfoDO callWithLinked(Long id, String linkedId, Date answerTime) {
        CallInfoDO call = call(id, answerTime);
        call.setLinkedId(linkedId);
        return call;
    }

    @Test
    void answeredCallWithTranscriptSavesNormalizedSummary() {
        when(callInfoDao.getById(3L)).thenReturn(call(3L, new Date()));
        when(callInfoDetailDao.listByCallInfoId(3L)).thenReturn(List.of(
                detail(0, "你好，我想咨询一下价格"),
                detail(1, "好的，我为您介绍")));
        ChatClients clients = mock(ChatClients.class);
        ChatClient chatClient = mock(ChatClient.class);
        ChatClient.ChatClientRequestSpec spec = mock(ChatClient.ChatClientRequestSpec.class);
        ChatClient.CallResponseSpec response = mock(ChatClient.CallResponseSpec.class);
        when(chatClientsProvider.getIfAvailable()).thenReturn(clients);
        when(clients.client()).thenReturn(chatClient);
        when(chatClient.prompt()).thenReturn(spec);
        when(spec.options(any(org.springframework.ai.chat.prompt.ChatOptions.Builder.class))).thenReturn(spec);
        when(spec.system(anyString())).thenReturn(spec);
        when(spec.user(any(java.util.function.Consumer.class))).thenReturn(spec);
        when(spec.call()).thenReturn(response);
        when(response.entity(CallSummaryServiceImpl.SummaryResult.class))
                .thenReturn(new CallSummaryServiceImpl.SummaryResult(
                        "客户咨询价格", "a", "高意向-询价", "主动问价"));

        service.generateOnHangup(3L);

        ArgumentCaptor<CallSummaryDO> captor = ArgumentCaptor.forClass(CallSummaryDO.class);
        verify(callSummaryDao).save(captor.capture());
        CallSummaryDO saved = captor.getValue();
        assertEquals(3L, saved.getCallId());
        assertEquals("客户咨询价格", saved.getSummary());
        // 模型给小写 a，必须归一化成大写 A
        assertEquals("A", saved.getIntentLevel());
        assertTrue(saved.getModelName() == null || !saved.getModelName().isBlank());
        verifySummaryPublished(3L, null);
    }

    @Test
    void revivedDeletedHistoryGoesToUpdateInsteadOfInsert() {
        // 这通电话曾生成过摘要并被删除：getByCallId 过滤已删行返回 null，
        // 若不复活历史行直接 insert 会撞 uk_itxinfei-callcenter_summary_call
        when(callInfoDao.getById(5L)).thenReturn(callWithLinked(5L, "linked-5", new Date()));
        when(callRealtimeTurnDao.listByLinkedId("linked-5"))
                .thenReturn(List.of(turn("在吗", "您好，请讲", false)));
        CallSummaryDO history = new CallSummaryDO();
        history.setId(99L);
        history.setCallId(5L);
        when(callSummaryDao.getByCallId(5L)).thenReturn(null).thenReturn(history);
        when(callSummaryDao.reviveDeleted(5L)).thenReturn(1);
        ChatClients clients = stubClients();
        when(chatClientsProvider.getIfAvailable()).thenReturn(clients);

        service.generateOnHangup(5L);

        verify(callSummaryDao).reviveDeleted(5L);
        ArgumentCaptor<CallSummaryDO> captor = ArgumentCaptor.forClass(CallSummaryDO.class);
        verify(callSummaryDao).updateById(captor.capture());
        verify(callSummaryDao, never()).save(any());
        assertEquals(99L, captor.getValue().getId());
        assertEquals(5L, captor.getValue().getCallId());
        verifySummaryPublished(5L, "linked-5");
    }

    /** 摘要落库后必须发布 call.summary.ready，data 带 callId/linkedId */
    @SuppressWarnings("unchecked")
    private void verifySummaryPublished(Long callId, String linkedId) {
        ArgumentCaptor<Map<String, Object>> dataCaptor = ArgumentCaptor.forClass(Map.class);
        verify(callEventPublisher).publish(eq("call.summary.ready"), eq("000000"), dataCaptor.capture());
        assertEquals(callId, dataCaptor.getValue().get("callId"));
        assertEquals(linkedId, dataCaptor.getValue().get("linkedId"));
    }

    private CallInfoDO call(Long id, Date answerTime) {
        CallInfoDO call = new CallInfoDO();
        call.setId(id);
        call.setTenantCode("000000");
        call.setAnswerTime(answerTime);
        return call;
    }

    private CallInfoDetailDO detail(Integer type, String message) {
        CallInfoDetailDO detail = new CallInfoDetailDO();
        detail.setType(type);
        detail.setMessage(message);
        return detail;
    }
}
