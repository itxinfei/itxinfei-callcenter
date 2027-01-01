package com.itxinfei.callcenter.aster.pojo.vo;

import com.itxinfei.callcenter.aster.dbs.entity.quality.QualityAppealDO;
import com.itxinfei.callcenter.aster.dbs.entity.quality.QualityInspectDO;
import com.itxinfei.callcenter.aster.dbs.entity.quality.QualitySampleDO;
import com.itxinfei.callcenter.aster.dbs.entity.quality.QualitySettingDO;
import com.itxinfei.callcenter.aster.dbs.entity.ticket.CallTicketDO;
import com.itxinfei.callcenter.aster.dbs.entity.ticket.CallTicketLogDO;
import com.itxinfei.callcenter.aster.pojo.vo.quality.QualityAppealVO;
import com.itxinfei.callcenter.aster.pojo.vo.quality.QualityInspectVO;
import com.itxinfei.callcenter.aster.pojo.vo.quality.QualitySampleVO;
import com.itxinfei.callcenter.aster.pojo.vo.quality.QualitySettingVO;
import com.itxinfei.callcenter.aster.pojo.vo.ticket.TicketLogVO;
import com.itxinfei.callcenter.aster.pojo.vo.ticket.TicketVO;
import com.itxinfei.callcenter.aster.service.impl.CallQualityServiceImpl;
import com.itxinfei.callcenter.aster.service.impl.QualityAppealServiceImpl;
import com.itxinfei.callcenter.aster.service.impl.QualitySampleServiceImpl;
import com.itxinfei.callcenter.aster.service.support.CallTicketService;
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
 * DEC-17 出参契约：质检（记录/设置/申诉/抽检）与工单（本体/流转/详情内嵌）改造后，
 * 出参不得再带基类内部字段。
 *
 * <p>这里钉住的是「防线本身」：谁往 VO 上加回 {@code tenantCode}/{@code createOrg}/
 * {@code params} 之类的基类字段，本测试立刻变红。</p>
 *
 * <p>工单详情原来直接内嵌三个实体，本批一并换成 VO；客户档案沿用既有的脱敏 {@code CustomerVO}。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
class Dec17QualityTicketVoContractTest {

    /**
     * 基类 TenantEntity 上属于「内部口径」的字段，一律不得出现在对外出参里。
     */
    private static final String[] INTERNAL_FIELDS = {
            "tenantCode", "createOrg", "updateUser", "updateTime", "deleteTime", "params"
    };

    /** 质检记录出参的白名单字段，多一个少一个都算契约被改 */
    private static final String[] INSPECT_KEYS = {
            "id", "callId", "phone", "extension", "callTime", "fileId",
            "scoreService", "scoreBusiness", "scoreStandard", "scoreEmotion", "scoreRecord",
            "totalScore", "level", "source", "inspector", "comment", "createTime"
    };

    /** 质检设置出参的白名单字段 */
    private static final String[] SETTING_KEYS = {
            "id", "enabled", "modelId", "source", "inspector", "prompt", "rules",
            "minSeconds", "autoSampleEnabled", "autoSampleRatio"
    };

    /** 质检申诉出参的白名单字段 */
    private static final String[] APPEAL_KEYS = {
            "id", "inspectId", "phone", "extension", "originalScore", "status", "reason",
            "reply", "revisedScore", "reviewTime", "reviewer", "createTime"
    };

    /** 抽检任务出参的白名单字段 */
    private static final String[] SAMPLE_KEYS = {
            "id", "name", "ratio", "beginTime", "endTime", "status", "totalCount",
            "successCount", "remark"
    };

    /** 工单出参的白名单字段 */
    private static final String[] TICKET_KEYS = {
            "id", "ticketNo", "title", "content", "phone", "callId", "source", "category",
            "priority", "status", "assignee", "assigneeGroup", "creator", "deadline",
            "closeTime", "closeRemark", "createTime"
    };

    /** 工单流转记录出参的白名单字段 */
    private static final String[] TICKET_LOG_KEYS = {
            "id", "ticketId", "action", "fromStatus", "toStatus", "operator", "remark", "createTime"
    };

    private final ObjectMapper json = new ObjectMapper();

    @Test
    void inspectVONeverLeaksTenantInternals() throws Exception {
        QualityInspectVO vo = new QualityInspectVO();
        vo.setId(1L);
        vo.setCallId(2L);
        vo.setPhone("13800000000");
        vo.setCallTime(LocalDateTime.of(2026, 12, 26, 10, 0));
        vo.setTotalScore(88);
        vo.setLevel(2);
        vo.setSource(1);
        vo.setCreateTime(LocalDateTime.of(2026, 12, 26, 10, 5));

        assertKeysAndNoInternals("质检记录", json.writeValueAsString(vo), INSPECT_KEYS);
    }

    @Test
    void settingVONeverLeaksTenantInternals() throws Exception {
        QualitySettingVO vo = new QualitySettingVO();
        vo.setId(1L);
        vo.setEnabled(1);
        vo.setModelId(3L);
        vo.setSource("TEXT");
        vo.setInspector("AI质检");
        vo.setRules("{\"dimensions\":[]}");
        vo.setMinSeconds(10);
        vo.setAutoSampleEnabled(0);
        vo.setAutoSampleRatio(10);

        assertKeysAndNoInternals("质检设置", json.writeValueAsString(vo), SETTING_KEYS);
    }

    @Test
    void appealVONeverLeaksTenantInternals() throws Exception {
        QualityAppealVO vo = new QualityAppealVO();
        vo.setId(1L);
        vo.setInspectId(2L);
        vo.setPhone("13800000000");
        vo.setOriginalScore(60);
        vo.setStatus(1);
        vo.setReviewTime(LocalDateTime.of(2026, 12, 26, 11, 0));
        vo.setCreateTime(LocalDateTime.of(2026, 12, 26, 10, 30));

        assertKeysAndNoInternals("质检申诉", json.writeValueAsString(vo), APPEAL_KEYS);
    }

    @Test
    void sampleVONeverLeaksTenantInternals() throws Exception {
        QualitySampleVO vo = new QualitySampleVO();
        vo.setId(1L);
        vo.setName("12月抽检");
        vo.setRatio(20);
        vo.setBeginTime(new Date(1766937600000L));
        vo.setEndTime(new Date(1767023999000L));
        vo.setStatus(0);
        vo.setTotalCount(0);
        vo.setSuccessCount(0);

        assertKeysAndNoInternals("抽检任务", json.writeValueAsString(vo), SAMPLE_KEYS);
        // beginTime/endTime 在实体里就是 Date，VO 照抄类型，避免序列化形态跟着变
        assertTrue(vo.getBeginTime() instanceof Date);
    }

    @Test
    void ticketVONeverLeaksTenantInternals() throws Exception {
        TicketVO vo = new TicketVO();
        vo.setId(1L);
        vo.setTicketNo("T20261226001");
        vo.setTitle("回访");
        vo.setPhone("13800000000");
        vo.setPriority(3);
        vo.setStatus(1);
        vo.setDeadline(new Date(1767100800000L));
        vo.setCreateTime(LocalDateTime.of(2026, 12, 26, 10, 0));

        String body = json.writeValueAsString(vo);
        assertKeysAndNoInternals("工单", body, TICKET_KEYS);
        assertFalse(body.contains("\"customerId\""), "customerId 是服务端挂档案用的关联，前端不用，不应外泄");
    }

    @Test
    void ticketLogVONeverLeaksTenantInternals() throws Exception {
        TicketLogVO vo = new TicketLogVO();
        vo.setId(1L);
        vo.setTicketId(2L);
        vo.setAction("create");
        vo.setToStatus(1);
        vo.setOperator(5L);
        vo.setCreateTime(LocalDateTime.of(2026, 12, 26, 10, 0));

        assertKeysAndNoInternals("工单流转记录", json.writeValueAsString(vo), TICKET_LOG_KEYS);
    }

    /** 映射转换：只带业务字段，时间字段类型与列表展示值都不丢 */
    @Test
    void mappingKeepsBusinessFieldsOnly() {
        CallQualityServiceImpl qualityService = new CallQualityServiceImpl(
                null, null, null, null, null, null, null);
        QualityInspectDO inspect = new QualityInspectDO();
        inspect.setCallId(2L);
        inspect.setPhone("13800000000");
        inspect.setTotalScore(88);
        inspect.setLevel(2);
        inspect.setCreateTime(LocalDateTime.of(2026, 12, 26, 10, 0));
        QualityInspectVO inspectVO = (QualityInspectVO) ReflectionTestUtils
                .invokeMethod(qualityService, "toVO", inspect);

        assertEquals(Integer.valueOf(88), inspectVO.getTotalScore());
        assertEquals(Integer.valueOf(2), inspectVO.getLevel());
        assertEquals("13800000000", inspectVO.getPhone(), "号码是运营数据，不做掩码");
        assertEquals(LocalDateTime.of(2026, 12, 26, 10, 0), inspectVO.getCreateTime(), "创建时间不能丢");

        QualitySettingDO setting = new QualitySettingDO();
        setting.setEnabled(1);
        setting.setModelId(3L);
        setting.setAutoSampleRatio(10);
        QualitySettingVO settingVO = (QualitySettingVO) ReflectionTestUtils
                .invokeMethod(qualityService, "toVO", setting);

        assertEquals(Long.valueOf(3L), settingVO.getModelId());
        assertEquals(Integer.valueOf(10), settingVO.getAutoSampleRatio());

        QualityAppealServiceImpl appealService = new QualityAppealServiceImpl(null, null, null);
        QualityAppealDO appeal = new QualityAppealDO();
        appeal.setInspectId(2L);
        appeal.setPhone("13800000000");
        appeal.setStatus(1);
        QualityAppealVO appealVO = (QualityAppealVO) ReflectionTestUtils
                .invokeMethod(appealService, "toVO", appeal);

        assertEquals(Long.valueOf(2L), appealVO.getInspectId());
        assertEquals(Integer.valueOf(1), appealVO.getStatus());

        QualitySampleServiceImpl sampleService = new QualitySampleServiceImpl(
                null, null, null, null, null);
        QualitySampleDO sample = new QualitySampleDO()
                .setName("12月抽检")
                .setRatio(20)
                .setStatus(0);
        sample.setBeginTime(new Date(1766937600000L));
        QualitySampleVO sampleVO = (QualitySampleVO) ReflectionTestUtils
                .invokeMethod(sampleService, "toVO", sample);

        assertEquals("12月抽检", sampleVO.getName());
        assertEquals(Integer.valueOf(20), sampleVO.getRatio());
        assertTrue(sampleVO.getBeginTime() instanceof Date, "抽检时间的类型须与实体一致");

        CallTicketService ticketService = new CallTicketService(
                null, null, null, null, null, null, null, null);
        CallTicketDO ticket = new CallTicketDO()
                .setTicketNo("T20261226001")
                .setTitle("回访")
                .setCustomerId(9L);
        ticket.setCreateTime(LocalDateTime.of(2026, 12, 26, 10, 0));
        TicketVO ticketVO = (TicketVO) ReflectionTestUtils.invokeMethod(ticketService, "toVO", ticket);

        assertEquals("T20261226001", ticketVO.getTicketNo());
        assertEquals(LocalDateTime.of(2026, 12, 26, 10, 0), ticketVO.getCreateTime());
        assertFalse(hasDeclaredField(TicketVO.class, "customerId"), "工单出参不带 customerId");

        CallTicketLogDO log = new CallTicketLogDO()
                .setTicketId(2L)
                .setAction("create");
        TicketLogVO logVO = (TicketLogVO) ReflectionTestUtils.invokeMethod(ticketService, "toVO", log);
        assertEquals("create", logVO.getAction());
        assertEquals(Long.valueOf(2L), logVO.getTicketId());
    }

    private boolean hasDeclaredField(Class<?> type, String name) {
        for (java.lang.reflect.Field field : type.getDeclaredFields()) {
            if (field.getName().equals(name)) {
                return true;
            }
        }
        return false;
    }

    private void assertKeysAndNoInternals(String domain, String body, String[] whitelist) throws Exception {
        var node = json.readTree(body);
        List<String> actualKeys = new ArrayList<>(node.propertyNames());
        assertEquals(Set.of(whitelist), Set.copyOf(actualKeys),
                domain + "出参字段集必须与 VO 声明一致（多出的字段多为基类内部口径泄漏），实际：" + actualKeys);
        for (String field : INTERNAL_FIELDS) {
            assertFalse(body.contains("\"" + field + "\""),
                    domain + "出参不应包含基类内部字段 " + field + "，实际响应：" + body);
        }
    }
}
