package com.itxinfei.callcenter.aster.handler.nodes.granter;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.StrUtil;
import com.itxinfei.callcenter.aster.constants.CallMessageTypeEnum;
import com.itxinfei.callcenter.aster.constants.VariableNameEnum;
import com.itxinfei.callcenter.aster.handler.nodes.NodeContext;
import com.itxinfei.callcenter.aster.handler.nodes.NodeGranter;
import com.itxinfei.callcenter.aster.handler.nodes.NodeResult;
import com.itxinfei.callcenter.aster.pojo.UserIntent;
import com.itxinfei.callcenter.aster.service.IProcessService;
import com.itxinfei.callcenter.aster.service.support.ServiceEvalService;
import com.itxinfei.callcenter.aster.service.support.VoicePathResolver;
import com.itxinfei.callcenter.aster.utils.RecordUtil;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.asteriskjava.fastagi.AgiChannel;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.aster.internal.utils.AgiContext;
import com.itxinfei.callcenter.platform.util.support.CallcenterSpelExpressionParser;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.Date;

/**
 * 转接
 */
@Slf4j
@Component(TransferGranter.GRANT_TYPE)
@RequiredArgsConstructor
public class TransferGranter implements NodeGranter<UserIntent.Node.TransferNode> {

    public static final String GRANT_TYPE = "transfer";

    /** 转接成功后落在通道缓存里的坐席分机，供话单收尾时回填 extension */
    public static final String TRANSFER_EXTENSION = "transferExtension";

    /** 转接成功（队列接起坐席）的那一刻，供话单收尾时写转接记录的时间点 */
    public static final String TRANSFER_TIME = "transferTime";

    /** 非转人工链路（呼入直转坐席、呼入进队列）接听的坐席分机，同样供话单收尾回填 */
    public static final String AGENT_EXTENSION = "agentExtension";

    private final SpelExpressionParser parser = new CallcenterSpelExpressionParser();

    /** 该通道是否已转人工成功（只有 through 分支会写这个标记） */
    public static boolean isTransferred(AgiChannel channel) {
        return Boolean.TRUE.equals(AgiContext.cache(channel).get(GRANT_TYPE));
    }

    /** 转人工接听的坐席分机；未转接成功或取不到返回 null */
    public static String transferredExtension(AgiChannel channel) {
        Object extension = AgiContext.cache(channel).get(TRANSFER_EXTENSION);
        return extension instanceof String ? (String) extension : null;
    }

    /** 转人工接起的时刻；未转接成功返回 null */
    public static Date transferredTime(AgiChannel channel) {
        Object time = AgiContext.cache(channel).get(TRANSFER_TIME);
        return time instanceof Date ? (Date) time : null;
    }

    /**
     * 记住这条通道最后接听的坐席分机（呼入直转坐席 / 呼入进队列时调用）。
     * 话单收尾读 {@link #agentExtension(AgiChannel)} 回填 {@code call_info.extension}。
     */
    public static void rememberAgent(AgiChannel channel, String agentInterface) {
        String extension = extensionOfInterface(agentInterface);
        if (extension != null) {
            AgiContext.cache(channel).put(AGENT_EXTENSION, extension);
        }
    }

    /** 非转人工链路接听的坐席分机；没接听或取不到返回 null */
    public static String agentExtension(AgiChannel channel) {
        Object extension = AgiContext.cache(channel).get(AGENT_EXTENSION);
        return extension instanceof String ? (String) extension : null;
    }

    /** 话单收尾用的坐席分机：优先转人工接听的那个，其次呼入直转坐席/进队列接听的那个 */
    public static String lastAgentExtension(AgiChannel channel) {
        String transferred = transferredExtension(channel);
        return transferred == null ? agentExtension(channel) : transferred;
    }

    /**
     * 从队列成员接口（{@code PJSIP/3001}、{@code Local/3001@from-queue}）里取分机号。
     * 取不到或不是合法分机时返回 null，不能把通道名写进业务字段。
     */
    /**
     * 从队列成员/桥接对端接口（{@code PJSIP/3001}、{@code PJSIP/3001-00000d5}、
     * {@code PJSIP/t000001_3001}、{@code Local/3001@ctx-xxx;2}）里取分机号。
     * 取不到或不是合法分机时返回 null，不能把通道名写进业务字段。
     */
    public static String extensionOfInterface(String memberInterface) {
        if (Fc.isBlank(memberInterface)) {
            return null;
        }
        String candidate = memberInterface.substring(memberInterface.lastIndexOf('/') + 1);
        int at = candidate.indexOf('@');
        if (at > 0) {
            candidate = candidate.substring(0, at);
        }
        // 通道名带唯一后缀：PJSIP/3001-00000d5；realtime 成员还带租户前缀：PJSIP/t000001_3001
        int dash = candidate.indexOf('-');
        if (dash > 0) {
            candidate = candidate.substring(0, dash);
        }
        int underscore = candidate.lastIndexOf('_');
        if (underscore >= 0) {
            candidate = candidate.substring(underscore + 1);
        }
        return candidate.matches("\\d{2,16}") ? candidate : null;
    }

    private final IProcessService processService;
    private final ServiceEvalService serviceEvalService;
    private final VoicePathResolver voicePathResolver;

    /**
     * QueueWithdrawCaller: 将呼叫者从队列中撤回至拨号计划。 <a href="https://docs.asterisk.org/Asterisk_22_Documentation/API_Documentation/AMI_Actions/QueueWithdrawCaller/">文档</a>
     */
    @Override
    public @NotNull NodeResult grant(NodeContext nodeContext, Object lastResult, UserIntent.Node.TransferNode node) {
        if (Fc.isNotBlank(node.getStartAnswer())){
            nodeContext.getSupport().playback(voicePathResolver.resolve(node.getStartAnswer()));
        }

        // 生成转人工以后的录音文件
        String monitorId = nodeContext.getSupport().mixMonitor(RecordUtil.getServerRecord());

        // 执行转接
        nodeContext.getSupport().exec("queue", node.getQueueName(), "cn", "", "", Fc.toStr(node.getRingTime()));
//            nodeContext.getSupport().getVariable("QUEUESTATUS")// 转接状态 如果接听了这个值是CONTINUE
        // 如果ABANDONED=TRUE,代表未接听电话
        boolean isSuccess = Fc.notEqualsValue(nodeContext.getSupport().getVariable("ABANDONED"), "TRUE");
        log.info("当前是否转接成功=={}", isSuccess);

        // 停止录音
        try {
            // 将录音文件保存到通道中，监听会保存到数据库
            nodeContext.getSupport().setVariable(VariableNameEnum.TRANSFER_RECORD_ID.getName(), monitorId);
            nodeContext.getSupport().stopMixMonitor(monitorId);
        } catch (Exception e) {
            log.error("转人工录音停止失败, channel={}", nodeContext.getSupport().getName(), e);
        }

        if (isSuccess) {
            // 记录电话转接了人工
            AgiContext.cache(nodeContext.getSupport().channel()).put(GRANT_TYPE, Boolean.TRUE);

            // 记住是哪个坐席接的：话单收尾时写进 call_info.extension，统计才知道人
            try {
                String memberInterface = nodeContext.getSupport().getVariable("MEMBERINTERFACE");
                String bridgePeer = nodeContext.getSupport().getVariable("BRIDGEPEER");
                String extension = extensionOfInterface(memberInterface);
                if (extension == null) {
                    extension = extensionOfInterface(bridgePeer);
                }
                log.info("转人工接听通道==>>memberInterface={}, bridgePeer={}, extension={}",
                        memberInterface, bridgePeer, extension);
                AgiContext.cache(nodeContext.getSupport().channel()).put(TRANSFER_EXTENSION, extension);
                AgiContext.cache(nodeContext.getSupport().channel())
                        .put(TRANSFER_TIME, DateUtil.date());
            } catch (Exception e) {
                log.warn("转人工读取接听坐席失败, channel={}", nodeContext.getSupport().getName(), e);
            }

            // 保存会话记录
            processService.saveMessage(nodeContext.getSupport().getUniqueId(), "转接人工：成功", monitorId, CallMessageTypeEnum.TRANSFER);

            // 转人工成功后播评价。注意顺序：这里的收键会发生在 through 下一节点之前，
            // 若流程后面还有播报，客户会先打分再听后面的内容，配置时把评价留在流程末尾。
            // 客户已经挂断（队列是等客户挂断才返回的）时别再往死通道上播评价，否则白白占线程到超时。
            if (nodeContext.getSupport().isHangup()) {
                log.info("转人工已接通，但客户已挂断，跳过评价播报");
            } else {
                serviceEvalService.evaluate(nodeContext.getSupport(), node.getQueueName());
            }

            return NodeResult.builder()
                    .result(Fc.isBlank(node.getThrough().getResult()) ? null : resultIfNull(parser.parseExpression(node.getThrough().getResult()).getValue(nodeContext.getContext())))
                    .nextId(node.getThrough().getNextNode())
                    .build();
        } else {
            // 保存会话记录
            processService.saveMessage(nodeContext.getSupport().getUniqueId(), "转接人工：失败", (String) null, CallMessageTypeEnum.TRANSFER);

            return NodeResult.builder()
                    .result(Fc.isBlank(node.getUnThrough().getResult()) ? null : resultIfNull(parser.parseExpression(node.getUnThrough().getResult()).getValue(nodeContext.getContext())))
                    .nextId(node.getUnThrough().getNextNode())
                    .build();
        }
    }

    private Object resultIfNull(Object result){
        if (result instanceof String){
            if (StrUtil.isBlank((String) result) || Fc.equalsValue(result, "null")){
                return null;
            }
        }
        return result;
    }

}
