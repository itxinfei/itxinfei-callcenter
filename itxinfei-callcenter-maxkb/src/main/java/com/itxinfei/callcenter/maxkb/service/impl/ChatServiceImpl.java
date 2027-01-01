package com.itxinfei.callcenter.maxkb.service.impl;

import cn.hutool.cache.CacheUtil;
import cn.hutool.cache.impl.TimedCache;
import cn.hutool.core.text.UnicodeUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import com.itxinfei.callcenter.maxkb.client.AgentClient;
import com.itxinfei.callcenter.maxkb.client.ChatApiClient;
import com.itxinfei.callcenter.maxkb.client.po.PageVO;
import com.itxinfei.callcenter.maxkb.client.po.agent.ApplicationKeyDO;
import com.itxinfei.callcenter.maxkb.client.po.client.ChatBO;
import com.itxinfei.callcenter.maxkb.client.po.client.MessageDO;
import com.itxinfei.callcenter.maxkb.service.IChatService;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import jodd.util.StringPool;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;

/**
 * 聊天服务实现
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatServiceImpl implements IChatService {

    private static final String KEY_TYPE = "Bearer ";
    private static final TimedCache<String, String> CHAT_ID_CACHE = CacheUtil.newTimedCache(1000 * 60 * 10);
    private static final TimedCache<String, String> API_KEY_CACHE = CacheUtil.newTimedCache(1000 * 60 * 10);

    private final AgentClient agentClient;
    private final ChatApiClient chatClient;

    @Override
    public String chat(String phone, String id, String issue, Boolean reChat) {
        String chatId = getChatId(phone+":"+id, id);

        MessageDO messageDO = chatClient.chatMessage(getApiKey(id), chatId, ChatBO.builder()
                .message(issue)
                .reChat(reChat)
                .stream(false)
                .build());
        // MaxKB 异常或未返回消息体时不再裸取字段触发 NPE，直接回明确错误；Rpc 模板需 code、message 两个参数
        CallcenterAssert.notNull(messageDO, CallcenterError.Rpc, null, "智能体回复为空");
        String content = UnicodeUtil.toString(messageDO.getContent());
        log.debug("智能体回复=====提问问题={}======返回结果={}", issue, content);
        if (StrUtil.isBlank(content)) {
            return StringPool.EMPTY;
        }
        return ObjectUtil.defaultIfNull(StrUtil.removeAny(StrUtil.cleanBlank(content), "*"), StringPool.EMPTY);
    }

    /**
     * 获取chatId
     *
     * @param cacheKey 缓存key
     * @param id       id
     * @return chatId
     */
    private String getChatId(String cacheKey, String id) {
        return CHAT_ID_CACHE.get(cacheKey, ()->{
            return chatClient.chatId(getApiKey(id));
        });
    }

    /**
     * 获取apiKey
     *
     * @param id id
     * @return apiKey
     */
    private String getApiKey(String id) {
        return API_KEY_CACHE.get(id, ()->{
            PageVO<ApplicationKeyDO> pageVO = agentClient.apiKeyList(id);
            CallcenterAssert.notNull(pageVO, CallcenterError.Rpc, null, "获取智能体API密钥失败");
            // 启用/永久标记可能为 null，统一按 TRUE.equals 拆箱，避免 NPE
            ApplicationKeyDO applicationKeyDO = (pageVO.getRecords() == null ? new ArrayList<ApplicationKeyDO>() : pageVO.getRecords()).stream()
                    .filter(key -> Boolean.TRUE.equals(key.getIsActive()))
                    .filter(key -> Boolean.TRUE.equals(key.getIsPermanent()))
                    .findFirst()
                    .orElseGet(() -> agentClient.createApiKey(id));
            CallcenterAssert.notNull(applicationKeyDO, CallcenterError.Rpc, null, "创建智能体API密钥失败");
            CallcenterAssert.isTrue(StrUtil.isNotBlank(applicationKeyDO.getSecretKey()), CallcenterError.Rpc, null, "智能体API密钥为空");
            return KEY_TYPE + applicationKeyDO.getSecretKey();
        });
    }

}
