package com.itxinfei.callcenter.aster.pojo.vo;

import com.itxinfei.callcenter.aster.constants.SeatStatusEnum;
import com.itxinfei.callcenter.aster.constants.SeatTypeEnum;
import com.itxinfei.callcenter.aster.controller.ServiceEvalController;
import com.itxinfei.callcenter.aster.dbs.entity.eval.ServiceEvalRecordDO;
import com.itxinfei.callcenter.aster.dbs.entity.eval.ServiceEvalSettingDO;
import com.itxinfei.callcenter.aster.dbs.entity.seat.CallSeatDO;
import com.itxinfei.callcenter.aster.dbs.entity.seat.CallShiftDO;
import com.itxinfei.callcenter.aster.pojo.vo.eval.ServiceEvalRecordVO;
import com.itxinfei.callcenter.aster.pojo.vo.eval.ServiceEvalSettingVO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.SeatVO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.ShiftVO;
import com.itxinfei.callcenter.aster.service.impl.CallSeatServiceImpl;
import com.itxinfei.callcenter.aster.service.impl.CallShiftServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * DEC-17 出参契约：坐席、班次、服务评价改造后，出参不得再带基类内部字段。
 *
 * <p>本批覆盖 {@code /seat/page}、{@code /seat/{id}}、{@code /seat-shift/page}、
 * {@code /seat-shift/list}、{@code /service-eval/setting}、{@code /service-eval/record/page}
 * 六个原来裸返实体的接口。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
class Dec17SeatShiftEvalVoContractTest {

    /**
     * 基类 TenantEntity 上属于「内部口径」的字段，一律不得出现在对外出参里。
     */
    private static final String[] INTERNAL_FIELDS = {
            "tenantCode", "createOrg", "updateUser", "updateTime", "deleteTime", "params"
    };

    /** 坐席出参的白名单字段 */
    private static final String[] SEAT_KEYS = {
            "id", "seatNo", "name", "extension", "endpointId", "seatType", "status",
            "registered", "maxConcurrent", "orgId", "userId", "enabled"
    };

    /** 班次出参的白名单字段 */
    private static final String[] SHIFT_KEYS = {
            "id", "name", "startTime", "endTime", "remark", "enabled"
    };

    /** 服务评价设置出参的白名单字段 */
    private static final String[] SETTING_KEYS = {
            "id", "mode", "promptFile", "keyTimeoutSeconds", "repeatTimes",
            "allowComment", "autoTicketOnLow", "enabled"
    };

    /** 服务评价记录出参的白名单字段 */
    private static final String[] RECORD_KEYS = {
            "id", "callId", "phone", "extension", "mode", "rawKey", "score",
            "evaluated", "channelType", "comment", "createTime"
    };

    private final ObjectMapper json = new ObjectMapper();

    @Test
    void seatVONeverLeaksTenantInternals() throws Exception {
        SeatVO vo = new SeatVO();
        vo.setId(1L);
        vo.setSeatNo("S1001");
        vo.setName("张三");
        vo.setExtension("8001");
        vo.setEndpointId("t000000_8001");
        vo.setSeatType(SeatTypeEnum.MANUAL);
        vo.setStatus(SeatStatusEnum.IDLE);
        vo.setRegistered(Boolean.TRUE);
        vo.setMaxConcurrent(1);
        vo.setOrgId(3L);
        vo.setUserId(9L);
        vo.setEnabled(Boolean.TRUE);

        assertKeysAndNoInternals("坐席", json.writeValueAsString(vo), SEAT_KEYS);
    }

    @Test
    void shiftVONeverLeaksTenantInternals() throws Exception {
        ShiftVO vo = new ShiftVO();
        vo.setId(1L);
        vo.setName("早班");
        vo.setStartTime("09:00:00");
        vo.setEndTime("18:00:00");
        vo.setRemark("含午休");
        vo.setEnabled(Boolean.TRUE);

        assertKeysAndNoInternals("班次", json.writeValueAsString(vo), SHIFT_KEYS);
    }

    @Test
    void serviceEvalVosNeverLeakTenantInternals() throws Exception {
        ServiceEvalSettingVO setting = new ServiceEvalSettingVO();
        setting.setId(1L);
        setting.setMode(1);
        setting.setPromptFile("/var/lib/asterisk/sounds/eval");
        setting.setKeyTimeoutSeconds(5);
        setting.setRepeatTimes(1);
        setting.setAllowComment(Boolean.FALSE);
        setting.setAutoTicketOnLow(0);
        setting.setEnabled(Boolean.TRUE);
        assertKeysAndNoInternals("评价设置", json.writeValueAsString(setting), SETTING_KEYS);

        ServiceEvalRecordVO record = new ServiceEvalRecordVO();
        record.setId(2L);
        record.setCallId("c-2026-1226");
        record.setPhone("13800000000");
        record.setExtension("8001");
        record.setMode(1);
        record.setRawKey("3");
        record.setScore(3);
        record.setEvaluated(Boolean.TRUE);
        record.setChannelType(1);
        record.setCreateTime(LocalDateTime.of(2026, 12, 26, 18, 0));
        assertKeysAndNoInternals("评价记录", json.writeValueAsString(record), RECORD_KEYS);
    }

    /** 映射转换：坐席的枚举与设备注册标记要保留，评价的原始键位与创建时间不能丢 */
    @Test
    void mappingKeepsBusinessFieldsOnly() {
        CallSeatServiceImpl seatService = new CallSeatServiceImpl(
                null, null, null, null, null, null, null, null, null, null, null, null, null, null,
                null, null);
        CallSeatDO seat = new CallSeatDO()
                .setId(1L)
                .setSeatNo("S1001")
                .setName("张三")
                .setExtension("8001")
                .setSeatType(SeatTypeEnum.MOBILE)
                .setStatus(SeatStatusEnum.BUSY)
                .setRegistered(Boolean.FALSE)
                .setMaxConcurrent(2);
        SeatVO seatVO = (SeatVO) ReflectionTestUtils.invokeMethod(seatService, "toVO", seat);

        assertEquals(SeatTypeEnum.MOBILE, seatVO.getSeatType());
        assertEquals(SeatStatusEnum.BUSY, seatVO.getStatus(), "状态枚举语义不能丢");
        assertEquals(Boolean.FALSE, seatVO.getRegistered(), "设备注册状态是计算字段，不属于基类泄漏面");
        assertEquals(Integer.valueOf(2), seatVO.getMaxConcurrent());

        CallShiftServiceImpl shiftService = new CallShiftServiceImpl(null, null);
        CallShiftDO shift = new CallShiftDO()
                .setId(2L)
                .setName("晚班")
                .setStartTime("22:00:00")
                .setEndTime("06:00:00")
                .setEnabled(Boolean.TRUE);
        ShiftVO shiftVO = (ShiftVO) ReflectionTestUtils.invokeMethod(shiftService, "toVO", shift);
        assertEquals("晚班", shiftVO.getName());
        assertEquals("06:00:00", shiftVO.getEndTime(), "跨天结束时间原样保留");

        ServiceEvalController controller = new ServiceEvalController(null, null);
        ServiceEvalSettingDO setting = new ServiceEvalSettingDO()
                .setId(1L)
                .setMode(2)
                .setAutoTicketOnLow(1)
                .setEnabled(Boolean.TRUE);
        ServiceEvalSettingVO settingVO = (ServiceEvalSettingVO) ReflectionTestUtils
                .invokeMethod(controller, "toSettingVO", setting);
        assertEquals(Integer.valueOf(2), settingVO.getMode());
        assertEquals(Integer.valueOf(1), settingVO.getAutoTicketOnLow());

        ServiceEvalRecordDO record = new ServiceEvalRecordDO()
                .setId(2L)
                .setCallId("c-2026-1226")
                .setPhone("13800000000")
                .setRawKey("4");
        record.setScore(4);
        // createTime 是基类字段，继承来的链式 setter 返回 BaseEntity，必须拆开写
        record.setCreateTime(LocalDateTime.of(2026, 12, 26, 18, 0));
        ServiceEvalRecordVO recordVO = (ServiceEvalRecordVO) ReflectionTestUtils
                .invokeMethod(controller, "toRecordVO", record);
        assertEquals("4", recordVO.getRawKey(), "原始键位是唯一证据，不能丢");
        assertEquals(LocalDateTime.of(2026, 12, 26, 18, 0), recordVO.getCreateTime(), "创建时间不能丢");
        assertFalse(hasDeclaredField(SeatVO.class, "password"));
        assertFalse(hasDeclaredField(ServiceEvalRecordVO.class, "tenantCode"), "出参不带租户内部口径");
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
