package com.itxinfei.callcenter.aster.service.impl;

import com.itxinfei.callcenter.aster.constants.KbSourceEnum;
import com.itxinfei.callcenter.aster.dbs.dao.agent.AgentKnowledgeDao;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallInfoDao;
import com.itxinfei.callcenter.aster.dbs.dao.seat.CallSeatDao;
import com.itxinfei.callcenter.aster.dbs.entity.agent.AgentKnowledgeDO;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.dbs.entity.seat.CallSeatDO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.SuggestionVO;
import com.itxinfei.callcenter.aster.realtime.knowledge.retriever.KbChunk;
import com.itxinfei.callcenter.aster.realtime.knowledge.retriever.KbQuery;
import com.itxinfei.callcenter.aster.realtime.knowledge.retriever.KbResult;
import com.itxinfei.callcenter.aster.realtime.knowledge.retriever.KbRetrieverFactory;
import com.itxinfei.callcenter.aster.realtime.knowledge.retriever.KnowledgeRetriever;
import com.itxinfei.callcenter.aster.realtime.seat.SeatAssistantBroadcaster;
import com.itxinfei.callcenter.platform.auth.utils.LoginUserContext;
import com.itxinfei.callcenter.platform.exception.CallcenterException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * 坐席助手订阅鉴权：仅本人坐席的转人工通话可订阅
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SeatAssistantServiceImplTest {

    @Mock
    private CallInfoDao callInfoDao;
    @Mock
    private CallSeatDao callSeatDao;
    @Mock
    private AgentKnowledgeDao agentKnowledgeDao;
    @Mock
    private KbRetrieverFactory retrieverFactory;
    @Mock
    private KnowledgeRetriever retriever;
    @Mock
    private SeatAssistantBroadcaster broadcaster;

    @InjectMocks
    private SeatAssistantServiceImpl service;

    @Test
    void allowsOwnExtensionCall() {
        try (MockedStatic<LoginUserContext> login = mockStatic(LoginUserContext.class)) {
            login.when(LoginUserContext::getUserId).thenReturn(7L);
            when(callSeatDao.listByUserId(7L)).thenReturn(List.of(seat("1001")));
            when(callInfoDao.getByLinkedId("17600000000.123")).thenReturn(call("1001"));

            service.checkAccess("17600000000.123");
        }
    }

    @Test
    void rejectsOtherExtensionCall() {
        try (MockedStatic<LoginUserContext> login = mockStatic(LoginUserContext.class)) {
            login.when(LoginUserContext::getUserId).thenReturn(7L);
            when(callSeatDao.listByUserId(7L)).thenReturn(List.of(seat("1001")));
            when(callInfoDao.getByLinkedId("17600000000.123")).thenReturn(call("1002"));

            assertThrows(CallcenterException.class, () -> service.checkAccess("17600000000.123"));
        }
    }

    @Test
    void rejectsCallNotTransferred() {
        try (MockedStatic<LoginUserContext> login = mockStatic(LoginUserContext.class)) {
            login.when(LoginUserContext::getUserId).thenReturn(7L);
            when(callSeatDao.listByUserId(7L)).thenReturn(List.of(seat("1001")));
            when(callInfoDao.getByLinkedId("17600000000.123")).thenReturn(call(null));

            assertThrows(CallcenterException.class, () -> service.checkAccess("17600000000.123"));
        }
    }

    @Test
    void rejectsMissingCall() {
        try (MockedStatic<LoginUserContext> login = mockStatic(LoginUserContext.class)) {
            login.when(LoginUserContext::getUserId).thenReturn(7L);
            when(callSeatDao.listByUserId(7L)).thenReturn(List.of(seat("1001")));

            assertThrows(CallcenterException.class, () -> service.checkAccess("17600000000.999"));
        }
    }

    @Test
    void suggestReturnsTopThreeSortedByScore() {
        try (MockedStatic<LoginUserContext> login = mockStatic(LoginUserContext.class)) {
            login.when(LoginUserContext::getUserId).thenReturn(7L);
            when(callSeatDao.listByUserId(7L)).thenReturn(List.of(seat("1001")));
            when(callInfoDao.getByLinkedId("17600000000.123")).thenReturn(callWithIvr("1001", 5L));
            when(agentKnowledgeDao.listByAgentId("5")).thenReturn(List.of(kb("话术库", KbSourceEnum.SYSTEM.getValue(), 0.1),
                    kb("FAQ", KbSourceEnum.MAXKB.getValue(), 0.1)));
            when(retrieverFactory.get(KbSourceEnum.SYSTEM)).thenReturn(retriever);
            when(retrieverFactory.get(KbSourceEnum.MAXKB)).thenReturn(retriever);
            when(retriever.retrieve(any(KbQuery.class))).thenReturn(result(
                            chunk(0.5, "T-A1", "先致歉"),
                            chunk(0.9, "T-A2", "再给方案")),
                    result(chunk(0.7, "T-B1", "补偿口径")));

            List<SuggestionVO> list = service.suggest("17600000000.123", "你们怎么还没处理");

            assertEquals(3, list.size());
            assertEquals("T-A2", list.get(0).getTitle());
            assertEquals(0.9, list.get(0).getScore());
            assertEquals("T-B1", list.get(1).getTitle());
            assertEquals("T-A1", list.get(2).getTitle());
            assertEquals("话术库", list.get(0).getKbName());
        }
    }

    @Test
    void suggestSkipsBrokenKbAndKeepsOthers() {
        try (MockedStatic<LoginUserContext> login = mockStatic(LoginUserContext.class)) {
            login.when(LoginUserContext::getUserId).thenReturn(7L);
            when(callSeatDao.listByUserId(7L)).thenReturn(List.of(seat("1001")));
            when(callInfoDao.getByLinkedId("17600000000.123")).thenReturn(callWithIvr("1001", 5L));
            when(agentKnowledgeDao.listByAgentId("5")).thenReturn(List.of(kb("坏库", KbSourceEnum.SYSTEM.getValue(), 0.1),
                    kb("好库", KbSourceEnum.MAXKB.getValue(), 0.1)));
            when(retrieverFactory.get(KbSourceEnum.SYSTEM)).thenThrow(new IllegalStateException("连接失败"));
            when(retrieverFactory.get(KbSourceEnum.MAXKB)).thenReturn(retriever);
            when(retriever.retrieve(any(KbQuery.class))).thenReturn(result(chunk(0.8, "T-B1", "正常片段")));

            List<SuggestionVO> list = service.suggest("17600000000.123", "什么时候能到");

            assertEquals(1, list.size());
            assertEquals("好库", list.get(0).getKbName());
            assertEquals("正常片段", list.get(0).getContent());
        }
    }

    @Test
    void suggestReturnsEmptyWhenBlankTextOrNoKb() {
        try (MockedStatic<LoginUserContext> login = mockStatic(LoginUserContext.class)) {
            login.when(LoginUserContext::getUserId).thenReturn(7L);
            when(callSeatDao.listByUserId(7L)).thenReturn(List.of(seat("1001")));
            when(callInfoDao.getByLinkedId("17600000000.123")).thenReturn(callWithIvr("1001", 5L));
            when(agentKnowledgeDao.listByAgentId("5")).thenReturn(List.of());

            assertTrue(service.suggest("17600000000.123", " ").isEmpty());
            assertTrue(service.suggest("17600000000.123", "在吗").isEmpty());
        }
    }

    @Test
    void suggestRejectsForeignCall() {
        try (MockedStatic<LoginUserContext> login = mockStatic(LoginUserContext.class)) {
            login.when(LoginUserContext::getUserId).thenReturn(7L);
            when(callSeatDao.listByUserId(7L)).thenReturn(List.of(seat("1001")));
            when(callInfoDao.getByLinkedId("17600000000.123")).thenReturn(callWithIvr("1002", 5L));

            assertThrows(CallcenterException.class,
                    () -> service.suggest("17600000000.123", "你好"));
        }
    }

    private AgentKnowledgeDO kb(String name, Integer source, Double similarity) {
        AgentKnowledgeDO kb = new AgentKnowledgeDO();
        kb.setName(name);
        kb.setSource(source);
        kb.setSimilarity(similarity);
        kb.setSearchMode("hybrid");
        return kb;
    }

    private KbResult result(KbChunk... chunks) {
        KbResult r = new KbResult();
        r.setChunks(java.util.Arrays.asList(chunks));
        return r;
    }

    private KbChunk chunk(double score, String title, String content) {
        KbChunk c = new KbChunk();
        c.setScore(score);
        c.setTitle(title);
        c.setContent(content);
        return c;
    }

    private CallSeatDO seat(String extension) {
        return new CallSeatDO().setExtension(extension);
    }

    private CallInfoDO call(String extension) {
        return new CallInfoDO().setExtension(extension);
    }

    private CallInfoDO callWithIvr(String extension, Long ivrId) {
        return new CallInfoDO().setExtension(extension).setIvrId(ivrId);
    }
}
