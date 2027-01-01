package com.itxinfei.callcenter.aster.pojo.vo;

import com.itxinfei.callcenter.aster.constants.CallTypeEnum;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.dbs.entity.realtime.CallRealtimeTurnDO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrDetailVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrMessageVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrTranscriptVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrTurnVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CallInfoVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.TransferVO;
import com.itxinfei.callcenter.aster.service.impl.CallCdrServiceImpl;
import com.itxinfei.callcenter.aster.service.realtime.CallRealtimeTurnService;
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
 * DEC-17 CDR 域出参契约：5 个原裸返 DO 的接口（分页 / 对话明细 / 转接链路 / 轮次 / 转写文本）
 * 改 VO 后，基类内部字段不得再出现在响应里；页面明确要用的 {@code createTime}/{@code updateTime}
 * 属有意保留，单独列明白名单。
 *
 * @author itxinfei（心飞为你飞）
 */
class Dec17CdrVoContractTest {

    /** 基类 TenantEntity 的内部口径字段，一律不得出现在对外出参里 */
    private static final String[] INTERNAL_FIELDS = {
            "tenantCode", "createOrg", "createUser", "updateUser", "updateTime", "deleteTime", "params"
    };

    /** 允许保留的基类展示字段：CDR 详情页/列表与转写页确实要用 */
    private static final String[] ALLOWED_BASE_FIELDS = {"createTime", "updateTime"};

    private static final String[] CALL_INFO_KEYS = {
            "id", "type", "phone", "outType", "extension", "ivrId", "isTransfer", "linkedId",
            "channelLine", "channelName", "context", "state", "hangupState", "hangupCause",
            "hangupUser", "callTime", "ringTime", "answerTime", "hangupTime", "fileId",
            "amdStatus", "promptTokens", "completionTokens", "interruptCount", "tokenCost",
            "repeatCount", "createTime"
    };

    private static final String[] DETAIL_EXTRA_KEYS = {
            "messages", "transfers", "agentName", "modelName", "modelProtocol", "voice",
            "messageCount", "userMessageCount", "botMessageCount", "usageDate",
            "usageSecondsToday", "usageCallCountToday", "usageCostToday"
    };

    private static final String[] TRANSFER_KEYS = {
            "id", "callInfoId", "extension", "queue", "uniqueId", "state", "hangupState",
            "hangupCause", "hangupExt", "readyTime", "ringTime", "answerTime", "hangupTime",
            "fileId", "createTime"
    };

    private static final String[] MESSAGE_KEYS = {
            "id", "callId", "transferId", "type", "fileId", "message", "createTime"
    };

    private static final String[] TURN_KEYS = {
            "id", "agentId", "linkedId", "channelName", "seq", "userText", "botText",
            "interrupted", "fileId", "createTime"
    };

    private static final String[] TRANSCRIPT_KEYS = {
            "id", "callId", "fileId", "engine", "status", "textContent", "sentenceCount",
            "durationSeconds", "costMs", "errorMsg", "retryCount", "createTime", "updateTime"
    };

    private final ObjectMapper json = new ObjectMapper();

    @Test
    void cdrVosNeverLeakTenantInternals() throws Exception {
        CallInfoVO info = new CallInfoVO();
        info.setId(1L);
        info.setPhone("13800000000");
        info.setType(CallTypeEnum.IN);
        info.setCallTime(new Date(0L));

        TransferVO transfer = new TransferVO();
        transfer.setId(2L);
        transfer.setExtension("1001");

        CdrMessageVO message = new CdrMessageVO();
        message.setId(3L);
        message.setMessage("你好");

        CdrTurnVO turn = new CdrTurnVO();
        turn.setId(4L);
        turn.setSeq(1);

        // 转写页展示「更新于」，只有它保留 updateTime
        CdrTranscriptVO transcript = new CdrTranscriptVO();
        transcript.setId(5L);
        transcript.setStatus(1);

        CdrDetailVO detail = new CdrDetailVO();
        detail.setId(6L);
        detail.setMessages(List.of(message));
        detail.setTransfers(List.of(transfer));

        for (Object vo : List.of(info, detail, transfer, message, turn)) {
            String body = json.writeValueAsString(vo);
            for (String field : INTERNAL_FIELDS) {
                boolean allowedHere = CdrTranscriptVO.class.isInstance(vo) && "updateTime".equals(field);
                if (allowedHere) {
                    continue;
                }
                assertFalse(body.contains("\"" + field + "\""),
                        vo.getClass().getSimpleName() + " 不应包含基类内部字段 " + field + "，实际：" + body);
            }
        }
        assertTrue(json.writeValueAsString(transcript).contains("\"updateTime\""),
                "转写出参需保留 updateTime 供页面展示「更新于」");
    }

    @Test
    void callInfoAndDetailKeysMatchWhitelist() throws Exception {
        assertEquals(Set.of(CALL_INFO_KEYS), keys(json.writeValueAsString(new CallInfoVO())),
                "通话记录出参字段集必须与 VO 声明一致");
        Set<String> expectedDetail = new java.util.HashSet<>(Set.of(CALL_INFO_KEYS));
        expectedDetail.addAll(Set.of(DETAIL_EXTRA_KEYS));
        assertEquals(expectedDetail, keys(json.writeValueAsString(new CdrDetailVO())),
                "详情出参字段集＝记录字段＋内嵌 VO＋AI 指标，多一个少一个都算契约被改");
    }

    @Test
    void transferMessageTurnTranscriptKeysMatchWhitelist() throws Exception {
        assertEquals(Set.of(TRANSFER_KEYS), keys(json.writeValueAsString(new TransferVO())));
        assertEquals(Set.of(MESSAGE_KEYS), keys(json.writeValueAsString(new CdrMessageVO())));
        assertEquals(Set.of(TURN_KEYS), keys(json.writeValueAsString(new CdrTurnVO())));
        assertEquals(Set.of(TRANSCRIPT_KEYS), keys(json.writeValueAsString(new CdrTranscriptVO())));
    }

    /** DO→VO 映射：业务字段与枚举照抄，createTime 保留、基类其余字段不跟出 */
    @Test
    void cdrMappingKeepsBusinessFieldsOnly() {
        // 第 7 参为 FunctionCodes（本用例只验 DO→VO 映射，传 null）；明文口径用 TRUE 保持原断言语义
        CallCdrServiceImpl service = new CallCdrServiceImpl(null, null, null, null, null, null, null, null);
        CallInfoDO row = new CallInfoDO()
                .setId(9L)
                .setType(CallTypeEnum.OUT)
                .setPhone("13800000000")
                .setCallTime(new Date(0L))
                .setRepeatCount(2);
        row.setCreateTime(LocalDateTime.of(1970, 1, 1, 0, 0));

        CallInfoVO vo = (CallInfoVO) ReflectionTestUtils.invokeMethod(service, "toInfoVO", row, Boolean.TRUE);

        assertEquals(9L, vo.getId());
        assertEquals("13800000000", vo.getPhone());
        assertEquals(CallTypeEnum.OUT, vo.getType(), "枚举类型必须与 DO 一致，不能换成字符串导致序列化变化");
        assertEquals(2, vo.getRepeatCount());
        assertEquals(LocalDateTime.of(1970, 1, 1, 0, 0), vo.getCreateTime());
        try {
            var internal = CallInfoVO.class.getDeclaredField("tenantCode");
            assertFalse(true, "VO 上不该存在 tenantCode 字段");
        } catch (NoSuchFieldException expected) {
            // 预期：字段不存在
        }

        CallRealtimeTurnService turnService = new CallRealtimeTurnService(null, null);
        CallRealtimeTurnDO turn = new CallRealtimeTurnDO()
                .setId(1L)
                .setSeq(3)
                .setUserText("在吗")
                .setBotText("您好")
                .setInterrupted(false);
        turn.setCreateTime(LocalDateTime.of(1970, 1, 1, 0, 0));
        CdrTurnVO turnVO = (CdrTurnVO) ReflectionTestUtils.invokeMethod(turnService, "toVO", turn);
        assertEquals(3, turnVO.getSeq());
        assertEquals("您好", turnVO.getBotText());
        assertEquals(LocalDateTime.of(1970, 1, 1, 0, 0), turnVO.getCreateTime());
    }

    private Set<String> keys(String body) throws Exception {
        return new java.util.HashSet<>(new ArrayList<>(json.readTree(body).propertyNames()));
    }
}
