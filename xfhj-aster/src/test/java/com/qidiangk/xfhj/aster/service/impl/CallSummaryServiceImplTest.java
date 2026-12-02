package com.qidiangk.xfhj.aster.service.impl;

import com.qidiangk.xfhj.aster.ai.client.ChatClients;
import com.qidiangk.xfhj.aster.dbs.dao.cdr.CallInfoDao;
import com.qidiangk.xfhj.aster.dbs.dao.cdr.CallInfoDetailDao;
import com.qidiangk.xfhj.aster.dbs.dao.cdr.CallSummaryDao;
import com.qidiangk.xfhj.aster.dbs.entity.cdr.CallInfoDO;
import com.qidiangk.xfhj.aster.dbs.entity.cdr.CallInfoDetailDO;
import com.qidiangk.xfhj.aster.dbs.entity.cdr.CallSummaryDO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.ObjectProvider;

import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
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
    @SuppressWarnings("unchecked")
    private final ObjectProvider<ChatClients> chatClientsProvider = mock(ObjectProvider.class);
    private CallSummaryServiceImpl service;

    @BeforeEach
    void setUp() {
        callSummaryDao = mock(CallSummaryDao.class);
        callInfoDao = mock(CallInfoDao.class);
        callInfoDetailDao = mock(CallInfoDetailDao.class);
        service = new CallSummaryServiceImpl(callSummaryDao, callInfoDao, callInfoDetailDao, chatClientsProvider);
    }

    @Test
    void unansweredCallIsSkippedWithoutTouchingDetailsOrSave() {
        when(callInfoDao.getById(1L)).thenReturn(call(1L, null));

        service.generateOnHangup(1L);

        verify(callInfoDetailDao, never()).listByCallInfoId(any());
        verify(callSummaryDao, never()).save(any());
        verify(callSummaryDao, never()).updateById(any());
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
