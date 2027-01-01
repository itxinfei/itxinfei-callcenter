package com.itxinfei.callcenter.aster.handler.service;

import cn.hutool.extra.spring.SpringUtil;
import tools.jackson.databind.ObjectMapper;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.EndpointsDao;
import com.itxinfei.callcenter.aster.dbs.entity.asterisk.EndpointsDO;
import com.itxinfei.callcenter.aster.pojo.UserIntent;
import com.itxinfei.callcenter.aster.service.IProcessService;
import com.itxinfei.callcenter.aster.utils.AsteriskChannelName;
import lombok.extern.slf4j.Slf4j;
import org.asteriskjava.fastagi.AgiChannel;
import org.asteriskjava.fastagi.AgiRequest;
import com.itxinfei.callcenter.aster.internal.agi.fastagi.support.AgiSupport;
import com.itxinfei.callcenter.aster.internal.audio.AsrClient;
import com.itxinfei.callcenter.aster.internal.audio.TtsClient;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.util.ReflectUtil;
import com.itxinfei.callcenter.platform.util.StringUtil;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static com.itxinfei.callcenter.aster.constants.VariableNameEnum.AGENT_ID;
import static com.itxinfei.callcenter.aster.constants.VariableNameEnum.ROUTE_ID;

/**
 * Agi交互逻辑支持类
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
public class AgiSupportImpl extends AgiSupport {

    private final EndpointsDao endpointsDao;
    private UserIntent.Node.StartNode startNode;

    public AgiSupportImpl(AgiChannel channel, AgiRequest request, Thread thread) {
        super(channel, request, thread);
        endpointsDao = SpringUtil.getBean(EndpointsDao.class);
    }

    public boolean isAgent() {
        String endpointName = AsteriskChannelName.endpointOf(super.channel().getName());
        EndpointsDO endpoint = SpringUtil.getBean(EndpointsDao.class).getById(endpointName);

        if (Fc.notNull(endpoint)) {
            if (StringUtil.contains(endpoint.getSetVar(), AGENT_ID.getName())){
                String routeId = super.getVariable(ROUTE_ID.getName());
                return Fc.isBlank(routeId);
            } else {
                String agentId = super.getVariable(AGENT_ID.getName());
                return Fc.isNotBlank(agentId);
            }
        }
        return Fc.isNotBlank(super.getVariable(AGENT_ID.getName()));
    }

    private UserIntent.Node.StartNode getStartNode() {
        if (startNode != null) {
            return startNode;
        }

        String routeId = super.getVariable(ROUTE_ID.getName());
        if (Fc.isNotBlank(routeId)){
            List<? extends UserIntent.Node> flowObj = SpringUtil.getBean(IProcessService.class).findCompleteFlow(Fc.toLong(routeId));
            if (Fc.isNotEmpty(flowObj)) {
                Optional<UserIntent.Node.StartNode> startNodeOptional = flowObj.stream()
                        .filter(node -> node instanceof UserIntent.Node.StartNode)
                        .map(node -> (UserIntent.Node.StartNode) node)
                        .findFirst();
                if (startNodeOptional.isPresent()) {
                    startNode = startNodeOptional.get();
                    return startNode;
                }
            }
        } else {
            log.warn("没有找到路由ID，智能体ID=={}", super.getVariable(AGENT_ID.getName()));
        }
        return null;
    }

    @Override
    public void realtimeData(Boolean isBot, byte[] pcm, String content) {

    }

    /**
     * 初始化asr
     *
     * @return asrClient
     */
    @Override
    protected AsrClient initAsr() {
        UserIntent.Node.StartNode node = getStartNode();
        if (node == null) {
            log.warn("未在流程中查找到开始节点，请检查流程配置或者使用了智能体对话，流程=={}", super.getVariable(ROUTE_ID.getName()));
            return null;
        }
        if (node.getAsr() == null) {
            log.error("开始节点未配置 ASR，本次呼叫降级为不可用，流程=={}", super.getVariable(ROUTE_ID.getName()));
            return null;
        }

        ObjectMapper objectMapper = SpringUtil.getBean(ObjectMapper.class);
        Class<? extends AsrClient> asrClass = node.getAsr().getAsrClientClass();
        try {
            if (Fc.isNotEmpty(node.getAsrOption())) {
                Class<?> parameterType = Arrays.stream(ReflectUtil.getConstructors(asrClass))
                        .filter(constructor -> constructor.getParameterTypes().length == 1)
                        .map(constructor -> constructor.getParameterTypes()[0])
                        .findFirst().orElse(null);

                return ReflectUtil.newInstance(asrClass, objectMapper.convertValue(node.getAsrOption(), parameterType));
            }
            return ReflectUtil.newInstance(asrClass);
        } catch (Exception exception) {
            // 云 ASR 凭据失效或网络不可达时不能拖垮整通电话：降级为不可用，
            // 由 playVoice/startRecognize 判空跳过语音交互，电话保持不断
            log.error("ASR 客户端初始化失败，本次呼叫降级为不可用，流程=={}, asr={}, 原因={}",
                    super.getVariable(ROUTE_ID.getName()), node.getAsr(), exception.getMessage());
            return null;
        }
    }

    /**
     * 初始化tts
     *
     * @return ttsClient
     */
    @Override
    protected TtsClient initTts() {
        UserIntent.Node.StartNode node = getStartNode();
        if (node == null) {
            log.warn("未在流程中查找到开始节点，请检查流程配置或者使用了智能体对话，流程=={}", super.getVariable(ROUTE_ID.getName()));
            return null;
        }
        if (node.getTts() == null) {
            log.error("开始节点未配置 TTS，本次呼叫降级为不可用，流程=={}", super.getVariable(ROUTE_ID.getName()));
            return null;
        }

        ObjectMapper objectMapper = SpringUtil.getBean(ObjectMapper.class);
        Class<? extends TtsClient> ttsClass = node.getTts().getTtsClientClass();
        try {
            if (Fc.isNotEmpty(node.getTtsOption())) {
                Class<?> parameterType = Arrays.stream(ReflectUtil.getConstructors(ttsClass)).filter(constructor -> constructor.getParameterTypes().length == 1)
                        .map(constructor -> constructor.getParameterTypes()[0])
                        .findFirst().orElse(null);

                return ReflectUtil.newInstance(ttsClass, objectMapper.convertValue(node.getTtsOption(), parameterType));
            }
            return ReflectUtil.newInstance(ttsClass);
        } catch (Exception exception) {
            log.error("TTS 客户端初始化失败，本次呼叫降级为不可用，流程=={}, tts={}, 原因={}",
                    super.getVariable(ROUTE_ID.getName()), node.getTts(), exception.getMessage());
            return null;
        }
    }

    public String getPhone() {
        String phone = super.getPhone();

        String endpointName = AsteriskChannelName.endpointOf(super.channel().getName());
        EndpointsDO endpoint = endpointsDao.getById(endpointName);
        if (endpoint != null) {
            if (endpoint.getAddZero()){
                phone = StringUtil.removePrefix(phone, "0");
            }

            if (Fc.isNotBlank(endpoint.getPrefix())){
                phone = StringUtil.removePrefix(phone, endpoint.getPrefix());
            }
        }
        return phone;
    }
}
