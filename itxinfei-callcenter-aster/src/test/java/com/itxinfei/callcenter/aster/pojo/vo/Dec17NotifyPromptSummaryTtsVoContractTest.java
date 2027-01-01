package com.itxinfei.callcenter.aster.pojo.vo;

import com.itxinfei.callcenter.aster.constants.VoicePurposeEnum;
import com.itxinfei.callcenter.aster.controller.TtsController;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallSummaryDO;
import com.itxinfei.callcenter.aster.dbs.entity.media.CallVoiceFileDO;
import com.itxinfei.callcenter.aster.dbs.entity.prompt.AiPromptDO;
import com.itxinfei.callcenter.aster.dbs.entity.ticket.CallNotifyDO;
import com.itxinfei.callcenter.aster.pojo.vo.media.VoiceFileVO;
import com.itxinfei.callcenter.aster.pojo.vo.prompt.AiPromptVO;
import com.itxinfei.callcenter.aster.pojo.vo.summary.SummaryVO;
import com.itxinfei.callcenter.aster.pojo.vo.ticket.NotifyVO;
import com.itxinfei.callcenter.aster.service.impl.AiPromptServiceImpl;
import com.itxinfei.callcenter.aster.service.impl.CallSummaryServiceImpl;
import com.itxinfei.callcenter.aster.service.impl.NotifyServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * DEC-17 出参契约：站内通知、AI 提示词、AI 通话摘要、TTS 预生成改造后，出参不得再带基类内部字段。
 *
 * <p>本批覆盖 {@code /notify/page}、{@code /prompt/{id}}、{@code /summary/{callId}}、{@code /tts/pregen}
 * 四个原来裸返实体的接口。</p>
 *
 * <p>审计字段口径：{@code createTime}/{@code updateUser}/{@code updateTime} 在页面确有展示（通知到达时间、
 * 提示词最后修改人/时间、摘要生成时间），且与同域既有列表 VO（{@code AiPromptListVO}）保持一致，故按白名单保留；
 * 租户、创建部门/人、删除时间、扩展参数属内部口径，一律禁止出现。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
class Dec17NotifyPromptSummaryTtsVoContractTest {

    /**
     * 基类上属于「内部口径」的字段，一律不得出现在对外出参里。
     * 注：createTime/updateUser/updateTime 因页面展示需要按白名单保留，不在此列。
     */
    private static final String[] FORBIDDEN_FIELDS = {
            "tenantCode", "createOrg", "createUser", "deleteTime", "params"
    };

    /** 站内通知出参的白名单字段 */
    private static final String[] NOTIFY_KEYS = {
            "id", "userId", "type", "title", "content", "bizType",
            "bizId", "readStatus", "readTime", "createTime"
    };

    /** AI 提示词详情出参的白名单字段 */
    private static final String[] PROMPT_KEYS = {
            "id", "contextKey", "content", "note", "updateUser", "updateTime"
    };

    /** AI 通话摘要详情出参的白名单字段 */
    private static final String[] SUMMARY_KEYS = {
            "id", "callId", "summary", "intentLevel", "intentLabel",
            "reason", "modelName", "createTime"
    };

    private final ObjectMapper json = new ObjectMapper();

    @Test
    void notifyVONeverLeaksTenantInternals() throws Exception {
        NotifyVO vo = new NotifyVO();
        vo.setId(1L);
        vo.setUserId(4L);
        vo.setType(1);
        vo.setTitle("工单派给你");
        vo.setContent("工单 #7 已派给你");
        vo.setBizType("ticket");
        vo.setBizId(7L);
        vo.setReadStatus(0);
        vo.setReadTime(new Date(0L));
        vo.setCreateTime(LocalDateTime.of(2026, 12, 26, 9, 30));

        assertKeysAndForbidden("站内通知", json.writeValueAsString(vo), NOTIFY_KEYS);
    }

    @Test
    void promptAndSummaryVosNeverLeakTenantInternals() throws Exception {
        AiPromptVO prompt = new AiPromptVO();
        prompt.setId(2L);
        prompt.setContextKey("INTENT_SYSTEM_PROMPT");
        prompt.setContent("你是意图识别助手，支持 {变量}");
        prompt.setNote("IVR 意图识别用");
        prompt.setUpdateUser(8L);
        prompt.setUpdateTime(LocalDateTime.of(2026, 12, 26, 10, 0));
        assertKeysAndForbidden("提示词", json.writeValueAsString(prompt), PROMPT_KEYS);

        SummaryVO summary = new SummaryVO();
        summary.setId(3L);
        summary.setCallId(202612261L);
        summary.setSummary("客户咨询宽带资费");
        summary.setIntentLevel("A");
        summary.setIntentLabel("高意向");
        summary.setReason("明确询问价格并索要报价");
        summary.setModelName("deepseek-chat");
        summary.setCreateTime(LocalDateTime.of(2026, 12, 26, 18, 0));
        assertKeysAndForbidden("摘要", json.writeValueAsString(summary), SUMMARY_KEYS);
    }

    /** 映射转换：业务字段与页面要用的审计字段都要保留，内部口径不能漏进出参 */
    @Test
    void mappingKeepsBusinessFieldsOnly() {
        NotifyServiceImpl notifyService = new NotifyServiceImpl(null);
        // AiPromptDO / CallNotifyDO 无链式 setter，逐条赋值
        CallNotifyDO notify = new CallNotifyDO();
        notify.setId(1L);
        notify.setType(5);
        notify.setBizId(7L);
        notify.setReadStatus(0);
        notify.setReadTime(new Date(0L));
        notify.setCreateTime(LocalDateTime.of(2026, 12, 26, 9, 30));
        NotifyVO notifyVO = (NotifyVO) ReflectionTestUtils.invokeMethod(notifyService, "toVO", notify);
        assertEquals(Integer.valueOf(5), notifyVO.getType());
        assertEquals(Long.valueOf(7L), notifyVO.getBizId(), "业务主键不能丢");
        assertEquals(LocalDateTime.of(2026, 12, 26, 9, 30), notifyVO.getCreateTime(), "到达时间页面要用");

        AiPromptServiceImpl promptService = new AiPromptServiceImpl(null);
        AiPromptDO prompt = new AiPromptDO();
        prompt.setId(2L);
        prompt.setContextKey("INTENT_SYSTEM_PROMPT");
        prompt.setContent("全文");
        prompt.setUpdateUser(8L);
        prompt.setUpdateTime(LocalDateTime.of(2026, 12, 26, 10, 0));
        AiPromptVO promptVO = (AiPromptVO) ReflectionTestUtils.invokeMethod(promptService, "toVO", prompt);
        assertEquals("INTENT_SYSTEM_PROMPT", promptVO.getContextKey());
        assertEquals("全文", promptVO.getContent(), "提示词全文是详情页的目的，不能丢");
        assertEquals(Long.valueOf(8L), promptVO.getUpdateUser(), "编辑页要显示最后修改人");

        CallSummaryServiceImpl summaryService = new CallSummaryServiceImpl(
                null, null, null, null, null, null);
        CallSummaryDO summary = new CallSummaryDO()
                .setId(3L)
                .setCallId(202612261L)
                .setSummary("客户咨询宽带资费")
                .setIntentLevel("A")
                .setIntentLabel("高意向")
                .setReason("明确询问价格并索要报价")
                .setModelName("deepseek-chat");
        summary.setCreateTime(LocalDateTime.of(2026, 12, 26, 18, 0));
        SummaryVO summaryVO = (SummaryVO) ReflectionTestUtils.invokeMethod(summaryService, "toVO", summary);
        assertEquals("明确询问价格并索要报价", summaryVO.getReason(), "判定依据是详情独有字段");
        assertEquals("A", summaryVO.getIntentLevel());
        assertEquals(LocalDateTime.of(2026, 12, 26, 18, 0), summaryVO.getCreateTime(), "生成时间页面要用");

        TtsController controller = new TtsController(null, null);
        CallVoiceFileDO voiceFile = new CallVoiceFileDO()
                .setId(9L)
                .setName("TTS合成-1")
                .setFileId(88L)
                .setFormat("wav")
                .setPurpose(VoicePurposeEnum.GENERAL)
                .setEnabled(Boolean.TRUE);
        VoiceFileVO voiceFileVO = (VoiceFileVO) ReflectionTestUtils.invokeMethod(controller, "toVO", voiceFile);
        assertEquals(Long.valueOf(88L), voiceFileVO.getFileId());
        assertEquals(VoicePurposeEnum.GENERAL, voiceFileVO.getPurpose(), "用途枚举语义不能丢");

        for (String forbidden : FORBIDDEN_FIELDS) {
            assertFalse(hasDeclaredField(NotifyVO.class, forbidden), "通知出参不应声明 " + forbidden);
            assertFalse(hasDeclaredField(AiPromptVO.class, forbidden), "提示词出参不应声明 " + forbidden);
            assertFalse(hasDeclaredField(SummaryVO.class, forbidden), "摘要出参不应声明 " + forbidden);
            assertFalse(hasDeclaredField(VoiceFileVO.class, forbidden), "语音文件出参不应声明 " + forbidden);
        }
        assertTrue(json.writeValueAsString(promptVO).contains("\"updateTime\""), "提示词要带更新时间");
    }

    private boolean hasDeclaredField(Class<?> type, String name) {
        for (java.lang.reflect.Field field : type.getDeclaredFields()) {
            if (field.getName().equals(name)) {
                return true;
            }
        }
        return false;
    }

    private void assertKeysAndForbidden(String domain, String body, String[] whitelist) throws Exception {
        var node = json.readTree(body);
        List<String> actualKeys = new ArrayList<>(node.propertyNames());
        assertEquals(Set.of(whitelist), Set.copyOf(actualKeys),
                domain + "出参字段集必须与 VO 声明一致（多出的字段多为基类内部口径泄漏），实际：" + actualKeys);
        for (String field : FORBIDDEN_FIELDS) {
            assertFalse(body.contains("\"" + field + "\""),
                    domain + "出参不应包含基类内部字段 " + field + "，实际响应：" + body);
        }
    }
}
