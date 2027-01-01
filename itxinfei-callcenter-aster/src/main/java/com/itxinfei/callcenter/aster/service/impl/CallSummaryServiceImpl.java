package com.itxinfei.callcenter.aster.service.impl;

import cn.hutool.core.util.StrUtil;
import com.itxinfei.callcenter.aster.ai.client.ChatClients;
import com.itxinfei.callcenter.aster.ai.client.CallcenterChatOptions;
import com.itxinfei.callcenter.aster.ai.enums.ChatModelType;
import com.itxinfei.callcenter.aster.constants.CallMessageTypeEnum;
import com.itxinfei.callcenter.aster.service.support.CallEventPublisher;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallInfoDao;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallInfoDetailDao;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallSummaryDao;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.mapper.CallSummaryMapper;
import com.itxinfei.callcenter.aster.dbs.dao.realtime.CallRealtimeTurnDao;
import com.itxinfei.callcenter.aster.dbs.entity.realtime.CallRealtimeTurnDO;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDetailDO;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallSummaryDO;
import com.itxinfei.callcenter.aster.pojo.vo.summary.SummaryListVO;
import com.itxinfei.callcenter.aster.pojo.vo.summary.SummaryQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.summary.SummaryVO;
import com.itxinfei.callcenter.aster.service.ICallSummaryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantBroker;
import com.itxinfei.callcenter.platform.rsp.Pg;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * AI 通话摘要服务实现
 *
 * <p>生成链路：轮次文本（call_info_detail）→ 大模型 JSON → call_summary upsert。
 * 三步任一缺失都只记日志跳过，不写脏数据、不影响通话。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CallSummaryServiceImpl extends BaseServiceImpl<CallSummaryMapper, CallSummaryDO>
        implements ICallSummaryService {

    /**
     * 单次喂给模型的轮次字符上限，超了从尾部截断（最近的对话信息量最大）
     */
    private static final int MAX_TRANSCRIPT_CHARS = 8000;

    private static final String SYSTEM_PROMPT = """
            你是呼叫中心通话摘要助手。根据通话轮次输出 JSON：
            {"summary":"80字以内中文摘要","intentLevel":"A|B|C|N","intentLabel":"不超过12个字的意向标签","reason":"不超过50字判定依据"}
            意向等级口径：A=高意向（明确购买/咨询且态度积极）；B=中意向（有兴趣但未确认）；C=低意向（无兴趣或拒绝）；N=无法判断或与业务无关。
            只输出 JSON，不要解释。""";

    private static final String USER_PROMPT = "通话轮次如下（按时间顺序）：\n${transcript}\n请输出 JSON。";

    private final CallSummaryDao callSummaryDao;
    private final CallInfoDao callInfoDao;
    private final CallInfoDetailDao callInfoDetailDao;
    /** 摘要生成完成后发布 webhook 事件，业务系统据此拉取摘要 */
    private final CallEventPublisher callEventPublisher;
    /** 轮次留档优先作为摘要数据源，碎消息表作兼容回退 */
    private final CallRealtimeTurnDao callRealtimeTurnDao;
    /** 大模型客户端惰性获取：未配置 API Key 时 Bean 不存在，摘要整体跳过 */
    private final ObjectProvider<ChatClients> chatClientsProvider;

    @Override
    public Pg<SummaryListVO> page(SummaryQueryVO query) {
        return callSummaryDao.page(query);
    }

    @Override
    public SummaryVO detail(Long callId) {
        if (callId == null) {
            return null;
        }
        CallSummaryDO summary = callSummaryDao.getByCallId(callId);
        // 未生成摘要是正常态（未配模型、无轮次文本），保持返回 null，不抛异常
        return summary == null ? null : toVO(summary);
    }

    @Override
    public void regenerate(Long callId) {
        doGenerate(callId);
    }

    @Override
    @Async("recordWaitExecutor")
    public void generateOnHangup(Long callId) {
        try {
            doGenerate(callId);
        } catch (Exception exception) {
            log.error("[摘要] 挂机自动生成失败 callId={}, error={}", callId, exception.getMessage(), exception);
        }
    }

    /**
     * 真正的生成逻辑，同步执行；调用方负责异步与异常兜底。
     */
    private void doGenerate(Long callId) {
        if (callId == null) {
            return;
        }
        // 异步线程无租户上下文：先按无租户读出通话行，再按行内租户读写明细与摘要
        CallInfoDO call = TenantBroker.noneAs(() -> callInfoDao.getById(callId));
        if (call == null) {
            log.warn("[摘要] 通话不存在 callId={}", callId);
            return;
        }
        if (call.getAnswerTime() == null) {
            log.info("[摘要] 未接通不生成摘要 callId={}", callId);
            return;
        }
        String tenantCode = StrUtil.blankToDefault(call.getTenantCode(), "000000");
        // 优先用轮次留档：能区分「客户/机器人」且带打断状态；没有再回退到碎消息表
        String transcript = TenantBroker.applyAs(tenantCode,
                tenant -> buildTranscriptFromTurns(callRealtimeTurnDao.listByLinkedId(call.getLinkedId())));
        if (StrUtil.isBlank(transcript)) {
            List<CallInfoDetailDO> details = TenantBroker.applyAs(tenantCode,
                    tenant -> callInfoDetailDao.listByCallInfoId(callId));
            transcript = buildTranscript(details);
        }
        if (StrUtil.isBlank(transcript)) {
            log.info("[摘要] 无轮次文本不生成摘要 callId={}", callId);
            return;
        }
        ChatClients chatClients = chatClientsProvider.getIfAvailable();
        if (chatClients == null) {
            log.warn("[摘要] 未配置大模型（缺少 API Key），跳过 callId={}", callId);
            return;
        }
        // 进 lambda 的变量必须不可变，transcript 前面回退赋值过
        final String promptTranscript = transcript;
        try {
            SummaryResult result = chatClients.client()
                    .prompt()
                    .options(CallcenterChatOptions.builder()
                            .temperature(0.3)
                            .maxTokens(1000)
                            .jsonMode())
                    .system(SYSTEM_PROMPT)
                    .user(u -> u.text(USER_PROMPT).param("transcript", promptTranscript))
                    .call()
                    .entity(SummaryResult.class);

            CallSummaryDO summary = TenantBroker.applyAs(tenantCode, tenant -> {
                CallSummaryDO existing = callSummaryDao.getByCallId(callId);
                if (existing == null) {
                    // 这通电话可能曾生成过摘要并被删除：存在性查询过滤已删行会误判不存在，
                    // 直接 insert 必撞 uk_itxinfei-callcenter_summary_call（唯一键不含 delete_time）。复活历史行再更新。
                    if (callSummaryDao.reviveDeleted(callId) > 0) {
                        existing = callSummaryDao.getByCallId(callId);
                    }
                }
                CallSummaryDO row = existing == null ? new CallSummaryDO() : existing;
                row.setCallId(callId);
                row.setSummary(result.summary());
                row.setIntentLevel(normalizeLevel(result.intentLevel()));
                row.setIntentLabel(result.intentLabel());
                row.setReason(result.reason());
                row.setModelName(modelName(chatClients));
                if (existing == null) {
                    callSummaryDao.save(row);
                } else {
                    callSummaryDao.updateById(row);
                }
                return row;
            });
            log.info("[摘要] 生成完成 callId={}, intentLevel={}, model={}",
                    callId, summary.getIntentLevel(), summary.getModelName());
            // 摘要已落库，通知订阅方（失败不影响主流程）
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("callId", callId);
            data.put("linkedId", call.getLinkedId());
            data.put("intentLevel", summary.getIntentLevel());
            data.put("intentLabel", summary.getIntentLabel());
            data.put("reason", summary.getReason());
            data.put("summary", summary.getSummary());
            callEventPublisher.publish("call.summary.ready", tenantCode, data);
        } catch (Exception exception) {
            log.error("[摘要] 大模型调用失败 callId={}, error={}", callId, exception.getMessage(), exception);
        }
    }

    /**
     * 轮次留档 → 摘要输入。每轮两行（客户/机器人），被打断的应答标注出来，
     * 便于模型判断沟通质量而不是把半截话当成完整应答。
     */
    private String buildTranscriptFromTurns(List<CallRealtimeTurnDO> turns) {
        if (turns == null || turns.isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        for (CallRealtimeTurnDO turn : turns) {
            if (StrUtil.isNotBlank(turn.getUserText())) {
                builder.append("客户：").append(turn.getUserText().trim()).append('\n');
            }
            if (StrUtil.isNotBlank(turn.getBotText())) {
                String suffix = Boolean.TRUE.equals(turn.getInterrupted()) ? "（被打断）" : "";
                builder.append("机器人：").append(turn.getBotText().trim()).append(suffix).append('\n');
            }
        }
        return truncateTail(builder.toString().trim());
    }

    private String truncateTail(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        return text.length() > MAX_TRANSCRIPT_CHARS
                ? text.substring(text.length() - MAX_TRANSCRIPT_CHARS) : text;
    }

    /**
     * 碎消息 → 「角色：内容」按行拼接，超长从尾部截断（历史链路兼容）
     */
    private String buildTranscript(List<CallInfoDetailDO> details) {
        if (details == null || details.isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        for (CallInfoDetailDO detail : details) {
            if (detail.getMessage() == null || detail.getMessage().isBlank()) {
                continue;
            }
            builder.append(roleOf(detail.getType())).append("：").append(detail.getMessage().trim()).append('\n');
        }
        return truncateTail(builder.toString().trim());
    }

    private String roleOf(Integer type) {
        if (CallMessageTypeEnum.KF.toValue().equals(type)) {
            return "客服";
        }
        if (CallMessageTypeEnum.TRANSFER.toValue().equals(type)) {
            return "转接";
        }
        return "客户";
    }

    /**
     * 意向等级只认 A/B/C/N，其余一律 N（模型偶发小写或带说明文字）
     */
    private String normalizeLevel(String level) {
        String normalized = StrUtil.emptyToDefault(StrUtil.trim(level), "N").toUpperCase();
        return switch (normalized) {
            case "A", "B", "C" -> normalized;
            default -> "N";
        };
    }

    private String modelName(ChatClients chatClients) {
        ChatModelType primary = chatClients.primaryType();
        return primary == null ? null : primary.name();
    }

    /**
     * DEC-17：对外只给 VO，基类内部字段不再出现在响应里。
     */
    private SummaryVO toVO(CallSummaryDO summary) {
        SummaryVO vo = new SummaryVO();
        BeanUtils.copyProperties(summary, vo);
        return vo;
    }

    /**
     * 摘要模型输出结构
     */
    public record SummaryResult(String summary, String intentLevel, String intentLabel, String reason) {}
}
