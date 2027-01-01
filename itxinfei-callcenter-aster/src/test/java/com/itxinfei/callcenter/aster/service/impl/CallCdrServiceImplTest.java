package com.itxinfei.callcenter.aster.service.impl;

import com.itxinfei.callcenter.aster.constants.CallMessageTypeEnum;
import com.itxinfei.callcenter.aster.dbs.dao.agent.CallAgentDao;
import com.itxinfei.callcenter.aster.dbs.dao.budget.mapper.RealtimeUsageMapper;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.CdrDao;
import com.itxinfei.callcenter.aster.dbs.dao.model.CallModelDao;
import com.itxinfei.callcenter.aster.dbs.dao.seat.CallSeatScheduleDao;
import com.itxinfei.callcenter.aster.dbs.entity.agent.AgentDO;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDetailDO;
import com.itxinfei.callcenter.aster.dbs.entity.model.ModelDO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrDimensionStatVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrRecordingVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrStatsVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.SeatWorktimeVO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.SeatSchedulePageVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.itxinfei.callcenter.aster.service.ICdrExportAuditService;
import com.itxinfei.callcenter.aster.service.support.FunctionCodes;
import com.itxinfei.callcenter.platform.exception.CallcenterException;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.resource.api.feign.FileClient;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 通话记录服务：归属校验、查询条件校验、时间解析、统计与导出口径。
 *
 * <p>CDR 是只读模块，数据由呼叫链路写入；这里把「查不到/越权ID 报错」和
 * 「筛选条件非法直接拒绝」的口径钉住，避免前端拿到空列表却以为没数据。</p>
 */
@ExtendWith(MockitoExtension.class)
class CallCdrServiceImplTest {

    @Mock
    private CdrDao cdrDao;
    @Mock
    private CallAgentDao callAgentDao;
    @Mock
    private CallModelDao callModelDao;
    @Mock
    private RealtimeUsageMapper realtimeUsageMapper;
    @Mock
    private CallSeatScheduleDao callSeatScheduleDao;
    @Mock
    private ICdrExportAuditService cdrExportAuditService;
    @Mock
    private FunctionCodes functionCodes;
    @Mock
    private FileClient fileClient;

    private CallCdrServiceImpl service;

    @BeforeEach
    void setUp() {
        // 默认给导出权限，避免与本用例要断言的其它口径抢戏；具体用例可覆盖
        lenient().when(functionCodes.canExport()).thenReturn(true);
        service = new CallCdrServiceImpl(cdrDao, callAgentDao, callModelDao, realtimeUsageMapper,
                callSeatScheduleDao, cdrExportAuditService, functionCodes, fileClient);
    }

    // ---------------- 归属校验 ----------------

    @Test
    void detailRejectsNullId() {
        CallcenterException ex = assertThrows(CallcenterException.class, () -> service.detail(null));
        assertEquals("通话记录ID不能为空", ex.getMessage());
    }

    @Test
    void detailRejectsMissingCall() {
        when(cdrDao.getCall(1L)).thenReturn(null);

        CallcenterException ex = assertThrows(CallcenterException.class, () -> service.detail(1L));
        assertEquals("通话记录不存在", ex.getMessage());
        verifyNoInteractions(callAgentDao, callModelDao, realtimeUsageMapper);
    }

    @Test
    void messagesRejectsMissingCall() {
        when(cdrDao.getCall(2L)).thenReturn(null);

        CallcenterException ex = assertThrows(CallcenterException.class, () -> service.messages(2L));
        assertEquals("通话记录不存在", ex.getMessage());
        verify(cdrDao).getCall(2L);
    }

    @Test
    void transfersRejectsMissingCall() {
        when(cdrDao.getCall(3L)).thenReturn(null);

        CallcenterException ex = assertThrows(CallcenterException.class, () -> service.transfers(3L));
        assertEquals("通话记录不存在", ex.getMessage());
    }

    // ---------------- page ----------------

    @Test
    void pageRejectsNullQuery() {
        CallcenterException ex = assertThrows(CallcenterException.class, () -> service.page(null));
        assertEquals("查询条件不能为空", ex.getMessage());
    }

    @Test
    void pageRejectsInvalidType() {
        CdrQueryVO query = new CdrQueryVO();
        query.setType(9);

        CallcenterException ex = assertThrows(CallcenterException.class, () -> service.page(query));
        assertEquals("呼叫类型只能是 1、2、3", ex.getMessage());
    }

    @Test
    void pageRejectsInvalidOutType() {
        CdrQueryVO query = new CdrQueryVO();
        query.setOutType(99);

        CallcenterException ex = assertThrows(CallcenterException.class, () -> service.page(query));
        assertEquals("呼出类型只能是 10、21、22", ex.getMessage());
    }

    @Test
    void pageRejectsInvalidState() {
        CdrQueryVO query = new CdrQueryVO();
        query.setState(7);

        CallcenterException ex = assertThrows(CallcenterException.class, () -> service.page(query));
        assertEquals("通话状态取值不合法", ex.getMessage());
    }

    @Test
    void pageRejectsInvalidHangupState() {
        CdrQueryVO query = new CdrQueryVO();
        query.setHangupState(5);

        CallcenterException ex = assertThrows(CallcenterException.class, () -> service.page(query));
        assertEquals("挂断状态取值不合法", ex.getMessage());
    }

    @Test
    void pageTrimsFiltersAndBlankToNull() {
        CdrQueryVO query = new CdrQueryVO();
        query.setPhone(" 13800001111 ");
        query.setExtension("   ");
        query.setChannelLine("\t");
        query.setLinkedId(" ");
        doReturn(Pg.of(0, List.of())).when(cdrDao).page(any(), any(), any());

        service.page(query);

        ArgumentCaptor<CdrQueryVO> captor = ArgumentCaptor.forClass(CdrQueryVO.class);
        verify(cdrDao).page(captor.capture(), isNull(), isNull());
        CdrQueryVO passed = captor.getValue();
        assertEquals("13800001111", passed.getPhone());
        assertNull(passed.getExtension());
        assertNull(passed.getChannelLine());
        assertNull(passed.getLinkedId());
    }

    @Test
    void pageRejectsEndTimeBeforeStartTime() {
        CdrQueryVO query = new CdrQueryVO();
        query.setBeginTime("2026-11-29 10:00:00");
        query.setEndTime("2026-11-29 09:00:00");

        CallcenterException ex = assertThrows(CallcenterException.class, () -> service.page(query));
        assertEquals("结束时间必须晚于开始时间", ex.getMessage());
    }

    @Test
    void pageRejectsBadTimeFormat() {
        CdrQueryVO query = new CdrQueryVO();
        query.setBeginTime("2026/11/29");

        CallcenterException ex = assertThrows(CallcenterException.class, () -> service.page(query));
        assertEquals("时间格式应为 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss", ex.getMessage());
    }

    @Test
    void pageParsesDateOnlyAsWholeDay() {
        CdrQueryVO query = new CdrQueryVO();
        query.setBeginTime("2026-11-29");
        query.setEndTime("2026-11-29");
        doReturn(Pg.of(0, List.of())).when(cdrDao).page(any(), any(), any());

        service.page(query);

        ArgumentCaptor<Date> start = ArgumentCaptor.forClass(Date.class);
        ArgumentCaptor<Date> end = ArgumentCaptor.forClass(Date.class);
        verify(cdrDao).page(any(), start.capture(), end.capture());
        SimpleDateFormat formatter = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        assertEquals("2026-11-29 00:00:00", formatter.format(start.getValue()));
        assertEquals("2026-11-29 23:59:59", formatter.format(end.getValue()));
    }

    @Test
    void pageMasksPhoneUnlessPlainCode() {
        CallInfoDO row = call(7L);
        row.setPhone("13800001111");
        doReturn(Pg.of(1, List.of(row))).when(cdrDao).page(any(), any(), any());

        // 无明文码：默认掩码
        var masked = service.page(new CdrQueryVO());
        assertEquals("138****1111", masked.getList().get(0).getPhone());

        // 持 cdr:phone:plain：保留完整号（超管同口径，见 FunctionCodes）
        when(functionCodes.canPlainPhone()).thenReturn(true);
        var plain = service.page(new CdrQueryVO());
        assertEquals("13800001111", plain.getList().get(0).getPhone());
    }

    // ---------------- detail ----------------

    @Test
    void detailCountsMessagesWithoutAgent() {
        CallInfoDO call = call(1L);
        call.setIvrId(null);
        when(cdrDao.getCall(1L)).thenReturn(call);
        when(cdrDao.listMessages(1L)).thenReturn(List.of(
                message(CallMessageTypeEnum.USER.toValue()),
                message(CallMessageTypeEnum.KF.toValue()),
                message(CallMessageTypeEnum.USER.toValue()),
                message(CallMessageTypeEnum.TRANSFER.toValue())));
        when(cdrDao.listTransfers(1L)).thenReturn(List.of());

        var detail = service.detail(1L);

        assertEquals(4, detail.getMessageCount());
        assertEquals(2, detail.getUserMessageCount());
        assertEquals(2, detail.getBotMessageCount());
        assertNull(detail.getAgentName());
        verifyNoInteractions(callAgentDao, callModelDao, realtimeUsageMapper);
    }

    @Test
    void detailFillsAiInsightWhenAgentExists() {
        LocalDate day = LocalDate.of(2026, 11, 29);
        CallInfoDO call = call(2L);
        call.setIvrId(7L);
        call.setCallTime(Date.from(day.atStartOfDay(ZoneId.systemDefault()).toInstant()));
        when(cdrDao.getCall(2L)).thenReturn(call);
        when(cdrDao.listMessages(2L)).thenReturn(List.of(message(CallMessageTypeEnum.USER.toValue())));
        when(cdrDao.listTransfers(2L)).thenReturn(List.of());

        AgentDO agent = new AgentDO();
        agent.setId(7L);
        agent.setName("售后机器人");
        agent.setVoice("voice-A");
        agent.setModelId(9L);
        when(callAgentDao.getById(7L)).thenReturn(agent);

        ModelDO model = new ModelDO();
        model.setId(9L);
        model.setName("gpt-realtime");
        model.setProtocol("openai-realtime");
        when(callModelDao.getById(9L)).thenReturn(model);

        when(realtimeUsageMapper.findSeconds(7L, "2026-11-29")).thenReturn(120L);
        when(realtimeUsageMapper.findCallCount(7L, "2026-11-29")).thenReturn(3L);
        when(realtimeUsageMapper.findCost(7L, "2026-11-29")).thenReturn(new BigDecimal("0.50"));

        var detail = service.detail(2L);

        assertEquals("售后机器人", detail.getAgentName());
        assertEquals("voice-A", detail.getVoice());
        assertEquals("gpt-realtime", detail.getModelName());
        assertEquals("openai-realtime", detail.getModelProtocol());
        assertEquals("2026-11-29", detail.getUsageDate());
        assertEquals(120L, detail.getUsageSecondsToday());
        assertEquals(3L, detail.getUsageCallCountToday());
        assertEquals(new BigDecimal("0.50"), detail.getUsageCostToday());
    }

    @Test
    void detailKeepsBaseFieldsWhenAgentMissing() {
        CallInfoDO call = call(3L);
        call.setIvrId(8L);
        when(cdrDao.getCall(3L)).thenReturn(call);
        when(cdrDao.listMessages(3L)).thenReturn(List.of());
        when(cdrDao.listTransfers(3L)).thenReturn(List.of());
        when(callAgentDao.getById(8L)).thenReturn(null);

        var detail = service.detail(3L);

        assertEquals(3L, detail.getId());
        assertEquals(0, detail.getMessageCount());
        assertNull(detail.getAgentName());
        assertNull(detail.getUsageDate());
    }

    // ---------------- recording ----------------

    @Test
    void recordingReturnsEmptyWhenFileIdBlank() {
        when(cdrDao.getCall(1L)).thenReturn(call(1L));

        CdrRecordingVO recording = service.recording(1L);

        assertNull(recording.getFileId());
        assertNull(recording.getUrl());
    }

    /** 批 80：录音不再回明文文件地址，改由 /cdr/{id}/recording/content 受控取字节 */
    @Test
    void recordingKeepsFileIdWithoutPlaintextUrl() {
        CallInfoDO row = call(1L);
        row.setFileId(" 10086 ");
        when(cdrDao.getCall(1L)).thenReturn(row);

        CdrRecordingVO recording = service.recording(1L);

        assertEquals(" 10086 ", recording.getFileId());
        assertNull(recording.getUrl());
    }

    @Test
    void recordingLeavesLocalPathWithoutUrl() {
        CallInfoDO row = call(1L);
        row.setFileId("/var/spool/asterisk/recording/20261129.wav");
        when(cdrDao.getCall(1L)).thenReturn(row);

        CdrRecordingVO recording = service.recording(1L);

        assertEquals("/var/spool/asterisk/recording/20261129.wav", recording.getFileId());
        assertNull(recording.getUrl());
    }

    // ---------------- stats ----------------

    @Test
    void statsRejectsBadDateFormat() {
        CallcenterException ex = assertThrows(CallcenterException.class, () -> service.stats("2026/11/29"));
        assertEquals("统计日期格式应为 yyyy-MM-dd", ex.getMessage());
    }

    @Test
    void statsRejectsOutOfRangeDate() {
        CallcenterException ex = assertThrows(CallcenterException.class, () -> service.stats("2100-01-01"));
        assertEquals("统计日期超出范围", ex.getMessage());
    }

    @Test
    void statsReturnsEmptyWhenNoRow() {
        when(cdrDao.stats(any(), any())).thenReturn(Map.of());
        when(cdrDao.hourly(any(), any())).thenReturn(List.of());

        CdrStatsVO stats = service.stats(LocalDate.now().toString());

        assertEquals(0L, stats.getTotalCalls());
        assertEquals(0L, stats.getAnsweredCalls());
        assertNotNull(stats.getHourly());
        assertEquals(24, stats.getHourly().size());
        assertEquals(0, stats.getHourly().get(0).getHour());
        assertEquals(23, stats.getHourly().get(23).getHour());
        assertTrue(stats.getHourly().stream().allMatch(h -> h.getTotal() == 0L));
    }

    @Test
    void statsComputesRatesAndFillsHourlyBuckets() {
        when(cdrDao.stats(any(), any())).thenReturn(Map.of(
                "total", 10, "answered", 4, "inbound", 6, "outbound", 3,
                "inner_call", 1, "ai", 1, "transferred", 2, "avg_duration", 90));
        when(cdrDao.hourly(any(), any())).thenReturn(List.of(
                Map.of("h", 2, "total", 3, "answered", 1),
                Map.of("h", 99, "total", 5, "answered", 5)));

        CdrStatsVO stats = service.stats("2026-11-29");

        assertEquals("2026-11-29", stats.getDate());
        assertEquals(10L, stats.getTotalCalls());
        assertEquals(4L, stats.getAnsweredCalls());
        assertEquals(6L, stats.getInboundCalls());
        assertEquals(3L, stats.getOutboundCalls());
        assertEquals(1L, stats.getInnerCalls());
        assertEquals(1L, stats.getAiCalls());
        assertEquals(2L, stats.getTransferCalls());
        assertEquals(90L, stats.getAvgDurationSeconds());
        assertEquals(40.0D, stats.getAnswerRate());
        assertEquals(25.0D, stats.getAiRate());
        assertEquals(24, stats.getHourly().size());
        assertEquals(3L, stats.getHourly().get(2).getTotal());
        assertEquals(1L, stats.getHourly().get(2).getAnswered());
        assertEquals(2L, stats.getHourly().get(2).getMissed());
        // DB 返回的小时超出 0-23 直接丢弃，不能把数组顶爆
        assertEquals(0L, stats.getHourly().get(1).getTotal());
    }

    // ---------------- report ----------------

    @Test
    void reportRejectsUnknownDimension() {
        CallcenterException ex = assertThrows(CallcenterException.class, () -> report("foo"));
        assertEquals("报表维度只支持 seat（坐席）、line（线路）或 queue（队列）", ex.getMessage());
    }

    @Test
    void reportDefaultsToSeatDimension() {
        when(cdrDao.seatReport(any(), any(), anyInt())).thenReturn(List.of());

        assertTrue(report(null).isEmpty());
        verify(cdrDao).seatReport(any(), any(), anyInt());
    }

    @Test
    void reportDispatchesQueueDimension() {
        when(cdrDao.queueReport(any(), any(), anyInt())).thenReturn(List.of());

        assertTrue(report("QUEUE").isEmpty());
        verify(cdrDao).queueReport(any(), any(), anyInt());
    }

    @Test
    void reportDispatchesLineDimension() {
        when(cdrDao.lineReport(any(), any(), anyInt())).thenReturn(List.of());

        assertTrue(report(" line ").isEmpty());
        verify(cdrDao).lineReport(any(), any(), anyInt());
    }

    @Test
    void reportMapsRowsAndAnswerRate() {
        when(cdrDao.seatReport(any(), any(), anyInt())).thenReturn(List.of(Map.of(
                "dim_key", "3001", "total", 10, "answered", 4, "missed", 6,
                "inbound", 7, "outbound", 3, "transferred", 1,
                "talk_seconds", 900, "avg_seconds", 225)));

        List<CdrDimensionStatVO> rows = report("seat");

        assertEquals(1, rows.size());
        CdrDimensionStatVO row = rows.get(0);
        assertEquals("3001", row.getKey());
        assertEquals(10L, row.getTotal());
        assertEquals(4L, row.getAnswered());
        assertEquals(6L, row.getMissed());
        assertEquals(7L, row.getInbound());
        assertEquals(3L, row.getOutbound());
        assertEquals(1L, row.getTransferred());
        assertEquals(900L, row.getTalkSeconds());
        assertEquals(225L, row.getAvgSeconds());
        assertEquals(40.0D, row.getAnswerRate());
    }

    @Test
    void reportRejectsInvertedTimeRange() {
        CdrQueryVO query = new CdrQueryVO();
        query.setBeginTime("2026-11-29 10:00:00");
        query.setEndTime("2026-11-29 09:00:00");

        CallcenterException ex = assertThrows(CallcenterException.class, () -> service.report("seat", query));
        assertEquals("结束时间必须晚于开始时间", ex.getMessage());
    }

    // ---------------- exportCsv ----------------

    @Test
    void exportCsvRejectsOverLimit() {
        when(cdrDao.countForExport(any(), any(), any())).thenReturn(20001L);

        CallcenterException ex = assertThrows(CallcenterException.class, () -> service.exportCsv(new CdrQueryVO()));

        // 文案为全仓统一口径 ImportExportConstants.exceedMessage()，不含具体条数，只校验上限值与关键词
        assertTrue(ex.getMessage().contains("20000"));
        assertTrue(ex.getMessage().contains("单次导出上限"));
        verify(cdrDao).countForExport(any(), any(), any());
    }

    @Test
    void exportCsvBuildsHeaderAndEscapedRows() throws Exception {
        when(cdrDao.countForExport(any(), any(), any())).thenReturn(1L);
        CallInfoDO row = call(5L);
        row.setPhone("138,0000\"1111");
        row.setExtension("3001");
        row.setType(com.itxinfei.callcenter.aster.constants.CallTypeEnum.IN);
        row.setOutType(null);
        row.setState(com.itxinfei.callcenter.aster.constants.CallStateEnum.HANG);
        row.setHangupState(com.itxinfei.callcenter.aster.constants.CallHangStateEnum.NORMALLY);
        row.setIsTransfer(true);
        row.setAnswerTime(date("2026-11-29 10:00:00"));
        row.setHangupTime(date("2026-11-29 10:01:30"));
        when(cdrDao.listForExport(any(), any(), any(), anyInt())).thenReturn(List.of(row));

        String csv = new String(service.exportCsv(new CdrQueryVO()), StandardCharsets.UTF_8);

        assertTrue(csv.startsWith("\uFEFF拨打时间"));
        assertTrue(csv.contains("挂断原因,挂断方,是否转人工"));
        // 号码默认脱敏：该用例数据（含逗号/引号的 13 位）-> 138****1111；明文分支见下一用例
        assertTrue(csv.contains("\"138****1111\""));
        // CSV 每个文本列统一加双引号转义，分机与是否转人工也带引号
        assertTrue(csv.contains("\"3001\""));
        assertTrue(csv.contains("\"是\""));
        // 通话时长是纯数字列，不带引号
        assertTrue(csv.contains(",90,"));
        assertTrue(csv.endsWith("\r\n"));
    }

    @Test
    void exportCsvKeepsFullPhoneWhenMaskExplicitlyDisabled() throws Exception {
        when(cdrDao.countForExport(any(), any(), any())).thenReturn(1L);
        // 明文导出需同时满足「调用方 mask=false」与「持 cdr:phone:plain 码」
        when(functionCodes.canPlainPhone()).thenReturn(true);
        CallInfoDO row = call(6L);
        row.setPhone("13800001111");
        row.setExtension("3001");
        row.setType(com.itxinfei.callcenter.aster.constants.CallTypeEnum.IN);
        row.setState(com.itxinfei.callcenter.aster.constants.CallStateEnum.HANG);
        row.setHangupState(com.itxinfei.callcenter.aster.constants.CallHangStateEnum.NORMALLY);
        when(cdrDao.listForExport(any(), any(), any(), anyInt())).thenReturn(List.of(row));

        CdrQueryVO query = new CdrQueryVO();
        query.setMask(false);
        String csv = new String(service.exportCsv(query), StandardCharsets.UTF_8);

        assertTrue(csv.contains("\"13800001111\""));
    }

    // ---------------- 报表补齐：半小时趋势 / 转人工占比 / 坐席负荷 ----------------

    @Test
    void statsFillsHalfHourlyBuckets() {
        when(cdrDao.stats(any(), any())).thenReturn(Map.of(
                "total", 3, "answered", 1, "ai", 0, "transferred", 0));
        when(cdrDao.hourly(any(), any())).thenReturn(List.of());
        when(cdrDao.halfHourly(any(), any())).thenReturn(List.of(
                Map.of("slot", 0, "total", 2, "answered", 1),
                Map.of("slot", 47, "total", 1, "answered", 0),
                // 越界桶直接丢弃，不能把数组顶爆
                Map.of("slot", 99, "total", 5, "answered", 5)));

        CdrStatsVO stats = service.stats("2026-11-29");

        assertEquals(48, stats.getHalfHourly().size());
        assertEquals(0, stats.getHalfHourly().get(0).getSlot());
        assertEquals(2L, stats.getHalfHourly().get(0).getTotal());
        assertEquals(1L, stats.getHalfHourly().get(0).getMissed());
        assertEquals(1L, stats.getHalfHourly().get(47).getTotal());
        assertTrue(stats.getHalfHourly().get(1).getTotal() == 0L);
        assertEquals(0.0D, stats.getTransferRate());
    }

    @Test
    void statsComputesTransferRateSameDenominatorAsAiRate() {
        when(cdrDao.stats(any(), any())).thenReturn(Map.of(
                "total", 8, "answered", 4, "ai", 2, "transferred", 2));
        when(cdrDao.hourly(any(), any())).thenReturn(List.of());
        when(cdrDao.halfHourly(any(), any())).thenReturn(List.of());

        CdrStatsVO stats = service.stats("2026-11-29");

        // 分母都是已接听，AI 完成率与转人工占比同口径
        assertEquals(50.0D, stats.getAiRate());
        assertEquals(50.0D, stats.getTransferRate());
    }

    @Test
    void reportFillsTalkShareByTalkSeconds() {
        when(cdrDao.seatReport(any(), any(), anyInt())).thenReturn(List.of(
                Map.of("dim_key", "3001", "total", 2, "answered", 2, "missed", 0,
                        "inbound", 2, "outbound", 0, "transferred", 0,
                        "talk_seconds", 60, "avg_seconds", 30),
                Map.of("dim_key", "(未分配)", "total", 1, "answered", 1, "missed", 0,
                        "inbound", 1, "outbound", 0, "transferred", 0,
                        "talk_seconds", 180, "avg_seconds", 180)));

        List<CdrDimensionStatVO> rows = report("seat");

        assertEquals(25.0D, rows.get(0).getTalkShare());
        assertEquals(75.0D, rows.get(1).getTalkShare());
        // 占比来自通话时长，不是通话数
        assertEquals(60L, rows.get(0).getTalkSeconds());
    }

    @Test
    void reportLeavesTalkShareNullWhenNoTalkTime() {
        when(cdrDao.lineReport(any(), any(), anyInt())).thenReturn(List.of(
                Map.of("dim_key", "trunk_1", "total", 3, "answered", 0, "missed", 3,
                        "inbound", 3, "outbound", 0, "transferred", 0,
                        "talk_seconds", 0, "avg_seconds", 0)));

        List<CdrDimensionStatVO> rows = report("line");

        assertNull(rows.get(0).getTalkShare());
    }

    // ---------------- seatWorktime（计划 vs 实际） ----------------

    @Test
    void seatWorktimeRejectsInvertedRange() {
        CallcenterException ex = assertThrows(CallcenterException.class,
                () -> service.seatWorktime("2026-12-02", "2026-12-01"));
        assertEquals("结束日期不能早于开始日期", ex.getMessage());
    }

    @Test
    void seatWorktimeReturnsEmptyWhenNoOnlineAndNoPlan() {
        assertTrue(service.seatWorktime("2026-12-01", "2026-12-01").isEmpty());
    }

    @Test
    void seatWorktimeMergesPlanAndAddsAbsentRow() {
        when(cdrDao.seatWorktime(any(), any())).thenReturn(List.of(Map.of(
                "seat_id", 1, "seat_no", "MT0001", "name", "张三", "extension", "2001",
                "online_seconds", 3600, "talk_seconds", 1800, "busy_seconds", 600)));
        when(callSeatScheduleDao.listPlanSlots(any(), any())).thenReturn(List.of(
                planSlot(1L, "2026-12-01", "08:00:00", "12:00:00"),
                planSlot(2L, "2026-12-01", "09:00:00", "10:00:00")));

        List<SeatWorktimeVO> rows = service.seatWorktime("2026-12-01", "2026-12-01");

        assertEquals(2, rows.size());
        SeatWorktimeVO online = rows.get(0);
        assertEquals(1L, online.getSeatId());
        assertEquals(14400L, online.getPlanSeconds());
        assertEquals(-10800L, online.getDiffSeconds());
        assertEquals(25.0D, online.getCompletionRate());
        // 缺勤行：有排班但没上线，在线为 0，沉底
        SeatWorktimeVO absent = rows.get(1);
        assertEquals(2L, absent.getSeatId());
        assertEquals(0L, absent.getOnlineSeconds());
        assertEquals(3600L, absent.getPlanSeconds());
        assertEquals(-3600L, absent.getDiffSeconds());
        assertEquals(0D, absent.getCompletionRate());
    }

    @Test
    void seatWorktimeClipsCrossDayShiftToRange() {
        when(cdrDao.seatWorktime(any(), any())).thenReturn(List.of());
        when(callSeatScheduleDao.listPlanSlots(any(), any())).thenReturn(List.of(
                planSlot(9L, "2026-12-01", "22:00:00", "06:00:00")));

        List<SeatWorktimeVO> rows = service.seatWorktime("2026-12-01", "2026-12-01");

        assertEquals(1, rows.size());
        // 跨天班只计入 22:00—24:00 这 2 小时，次日凌晨部分属于次日
        assertEquals(7200L, rows.get(0).getPlanSeconds());
        assertEquals(-7200L, rows.get(0).getDiffSeconds());
    }

    @Test
    void seatWorktimeKeepsUnshiftedRowWithZeroPlan() {
        when(cdrDao.seatWorktime(any(), any())).thenReturn(List.of(Map.of(
                "seat_id", 3, "seat_no", "MT0003", "name", "李四", "extension", "2003",
                "online_seconds", 7200, "talk_seconds", 3600, "busy_seconds", 0)));

        List<SeatWorktimeVO> rows = service.seatWorktime("2026-12-01", "2026-12-01");

        assertEquals(1, rows.size());
        assertEquals(0L, rows.get(0).getPlanSeconds());
        assertEquals(7200L, rows.get(0).getDiffSeconds());
        assertEquals(0D, rows.get(0).getCompletionRate());
    }

    private static SeatSchedulePageVO planSlot(Long seatId, String date, String start, String end) {
        SeatSchedulePageVO slot = new SeatSchedulePageVO();
        slot.setSeatId(seatId);
        slot.setWorkDate(LocalDate.parse(date));
        slot.setStartTime(start);
        slot.setEndTime(end);
        return slot;
    }

    // ---------------- helpers ----------------

    private List<CdrDimensionStatVO> report(String dimension) {
        return service.report(dimension, new CdrQueryVO());
    }

    private static CallInfoDO call(Long id) {
        CallInfoDO call = new CallInfoDO();
        call.setId(id);
        return call;
    }

    private static CallInfoDetailDO message(Integer type) {
        CallInfoDetailDO message = new CallInfoDetailDO();
        message.setType(type);
        return message;
    }

    private static Date date(String text) throws Exception {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").parse(text);
    }
}
