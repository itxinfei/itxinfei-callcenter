package com.itxinfei.xfhj.aster.service.impl;

import com.itxinfei.xfhj.aster.constants.KbSourceEnum;
import com.itxinfei.xfhj.aster.constants.SearchModeEnum;
import com.itxinfei.xfhj.aster.dbs.dao.agent.AgentKnowledgeDao;
import com.itxinfei.xfhj.aster.dbs.dao.cdr.CallInfoDao;
import com.itxinfei.xfhj.aster.dbs.dao.seat.CallSeatDao;
import com.itxinfei.xfhj.aster.dbs.entity.agent.AgentKnowledgeDO;
import com.itxinfei.xfhj.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.xfhj.aster.dbs.entity.seat.CallSeatDO;
import com.itxinfei.xfhj.aster.pojo.vo.seat.SuggestionVO;
import com.itxinfei.xfhj.aster.realtime.knowledge.retriever.KbChunk;
import com.itxinfei.xfhj.aster.realtime.knowledge.retriever.KbQuery;
import com.itxinfei.xfhj.aster.realtime.knowledge.retriever.KbResult;
import com.itxinfei.xfhj.aster.realtime.knowledge.retriever.KbRetrieverFactory;
import com.itxinfei.xfhj.aster.realtime.knowledge.retriever.KnowledgeRetriever;
import com.itxinfei.xfhj.aster.realtime.seat.SeatAssistantBroadcaster;
import com.itxinfei.xfhj.aster.realtime.seat.SeatAssistantEvent;
import com.itxinfei.xfhj.aster.service.ISeatAssistantService;
import com.itxinfei.xfhj.platform.auth.utils.LoginUserContext;
import com.itxinfei.xfhj.platform.exception.JpowerAssert;
import com.itxinfei.xfhj.platform.exception.JpowerError;
import com.itxinfei.xfhj.platform.util.Fc;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 坐席实时助手实现：鉴权 + 事件转发。
 *
 * @author 心飞
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SeatAssistantServiceImpl implements ISeatAssistantService {

    /** 单库最多取几条片段，最终再截断到 {@link #MAX_SUGGESTIONS} */
    private static final int PER_KB_TOP = 2;
    private static final int MAX_SUGGESTIONS = 3;

    private final CallInfoDao callInfoDao;
    private final CallSeatDao callSeatDao;
    private final AgentKnowledgeDao agentKnowledgeDao;
    private final KbRetrieverFactory retrieverFactory;
    private final SeatAssistantBroadcaster broadcaster;

    @Override
    public void checkAccess(String linkedId) {
        JpowerAssert.isTrue(Fc.isNotBlank(linkedId), JpowerError.Business, "缺少通话标识");
        Long userId = LoginUserContext.getUserId();
        JpowerAssert.notNull(userId, JpowerError.Business, "未登录，无法使用坐席助手");
        List<CallSeatDO> mySeats = callSeatDao.listByUserId(userId);
        Set<String> myExtensions = mySeats.stream()
                .map(CallSeatDO::getExtension)
                .filter(Fc::isNotBlank)
                .collect(Collectors.toSet());
        JpowerAssert.isTrue(!myExtensions.isEmpty(), JpowerError.Business,
                "当前用户没有绑定坐席分机，无法使用坐席助手");
        // 转人工后 call_info.extension 记录在途坐席分机；纯机器人阶段无坐席，不允许订阅
        CallInfoDO call = callInfoDao.getByLinkedId(linkedId.trim());
        JpowerAssert.notNull(call, JpowerError.Business, "通话不存在");
        JpowerAssert.isTrue(Fc.isNotBlank(call.getExtension()), JpowerError.Business,
                "通话尚未转人工，暂无坐席助手事件");
        JpowerAssert.isTrue(myExtensions.contains(call.getExtension()), JpowerError.Business,
                "只能查看本人坐席的通话");
    }

    @Override
    public List<SuggestionVO> suggest(String linkedId, String text) {
        checkAccess(linkedId);
        if (Fc.isBlank(text)) {
            return List.of();
        }
        CallInfoDO call = callInfoDao.getByLinkedId(linkedId.trim());
        if (call == null || Fc.isNull(call.getIvrId())) {
            return List.of();
        }
        List<AgentKnowledgeDO> kbs = agentKnowledgeDao.listByAgentId(String.valueOf(call.getIvrId()));
        if (Fc.isEmpty(kbs)) {
            return List.of();
        }
        List<SuggestionVO> all = new ArrayList<>();
        for (AgentKnowledgeDO kb : kbs) {
            // 门控型知识库主要服务模型侧，坐席推荐只取通用库（这里不区分通道，按文本召回全部启用库）
            try {
                KnowledgeRetriever retriever = retrieverFactory.get(KbSourceEnum.of(kb.getSource()));
                KbQuery query = new KbQuery()
                        .setQuery(text)
                        .setTopK(PER_KB_TOP)
                        .setSimilarity(kb.getSimilarity())
                        .setMode(SearchModeEnum.of(kb.getSearchMode()))
                        .setConfig(kb.getSearchConfig());
                KbResult result = retriever.retrieve(query);
                for (KbChunk chunk : KbResult.filterByScore(result.getChunks(), kb.getSimilarity())) {
                    all.add(new SuggestionVO()
                            .setKbName(kb.getName())
                            .setTitle(chunk.getTitle())
                            .setContent(chunk.getContent())
                            .setScore(chunk.getScore()));
                    if (all.size() >= MAX_SUGGESTIONS * 4) {
                        break;
                    }
                }
            } catch (Exception e) {
                log.warn("[SeatAssistant] 话术召回失败, linkedId={}, kb={}, err={}", linkedId, kb.getName(), e.getMessage());
            }
        }
        // 有分数按分数降序，无分数的保留在后面
        all.sort(Comparator.comparingDouble((SuggestionVO s) -> s.getScore() == null ? -1 : s.getScore()).reversed());
        return all.stream().limit(MAX_SUGGESTIONS).toList();
    }

    @Override
    public void openStream(String linkedId, HttpServletRequest request, HttpServletResponse response) throws IOException {
        broadcaster.openStream(linkedId.trim(), request, response);
    }

    @Override
    public void publish(SeatAssistantEvent event) {
        broadcaster.publish(event);
    }
}
