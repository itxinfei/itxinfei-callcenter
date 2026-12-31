package com.itxinfei.callcenter.aster.service.impl;

import cn.hutool.core.date.DateUtil;
import com.itxinfei.callcenter.aster.constants.CallHangStateEnum;
import com.itxinfei.callcenter.aster.constants.CallStateEnum;
import com.itxinfei.callcenter.aster.constants.CallTypeEnum;
import com.itxinfei.callcenter.aster.constants.VariableNameEnum;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallInfoDao;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallTransferInfoDao;
import com.itxinfei.callcenter.aster.dbs.entity.asterisk.EndpointsDO;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import org.asteriskjava.fastagi.AgiChannel;
import org.asteriskjava.fastagi.AgiRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.itxinfei.callcenter.aster.internal.agi.fastagi.support.AgiSupport;
import com.itxinfei.callcenter.aster.service.ICallSummaryService;
import com.itxinfei.callcenter.aster.service.support.CallCustomerService;
import com.itxinfei.callcenter.aster.service.support.CallEventPublisher;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantBroker;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 外呼通话记录：拨号先落响铃态，挂机补接通时间与挂断原因。
 *
 * <p>这条链路以前完全不落库，所以两个方法里的每个字段口径都由测试钉住，
 * 免得后面有人"顺手优化"把 {@code Local/xxx@context} 这种通道名写回业务字段。</p>
 */
@ExtendWith(MockitoExtension.class)
class CallRecordRecorderTest {

    @Mock
    private CallInfoDao callInfoDao;

    @Mock
    private CallTransferInfoDao callTransferInfoDao;

    @Mock
    private CallEventPublisher callEventPublisher;

    @Mock
    private ICallSummaryService callSummaryService;

    @Mock
    private CallCustomerService callCustomerService;

    private CallRecordRecorder recorder;

    @BeforeEach
    void setUp() {
        recorder = new CallRecordRecorder(callInfoDao, callTransferInfoDao, callEventPublisher,
                callSummaryService, callCustomerService);
    }

    @Test
    void markMachineKeepsMachineHangupStateThroughFinish() {
        CallInfoDO call = new CallInfoDO().setLinkedId("u-machine");

        recorder.markMachine(call, "MACHINE");
        assertEquals(CallHangStateEnum.MACHINE, call.getHangupState());
        assertEquals("MACHINE", call.getAmdStatus());

        recorder.finish(call, false, null);
        // 挂机原因不能再被 Asterisk 的「正常」口径覆盖回 1000
        assertEquals(CallHangStateEnum.MACHINE, call.getHangupState());
        verify(callInfoDao).updateById(call);
    }

    @Test
    void markMachineIgnoresNullRecord() {
        assertDoesNotThrow(() -> recorder.markMachine(null, "MACHINE"));
    }

    @Test
    void channelNameIsNotWrittenIntoPhoneOrExtension() {
        AgiSupport support = agi("1701234567.0001", "Local/19999999999@from-internal-00000001;1",
                Map.of(VariableNameEnum.RECORD_ID.getName(), "rec-19999999999"));

        CallInfoDO call = recorder.beginOutbound(support, "19999999999@from-internal", "19999999999@from-internal", null);

        assertNotNull(call);
        assertEquals("19999999999", call.getPhone());
        // 分机必须 2-16 位纯数字，通道名里带 @ 的一律作废，不能写进扩展字段
        assertNull(call.getExtension());
        assertEquals("Local/19999999999@from-internal-00000001;1", call.getChannelName());
        assertNull(call.getChannelLine());
        verify(callInfoDao).save(call);
    }

    /** 呼入中继腿：拨号计划不下发线路变量，从通道名反解 trunk_<id>（V-D-T56-03，批 64） */
    @Test
    void inboundTrunkLegFallsBackToChannelNameEndpoint() {
        AgiSupport support = inbound("1701234567.0101", "PJSIP/trunk_115099999999999901-000015f7",
                "075588880000", Map.of());

        CallInfoDO call = recorder.begin(support, null);

        assertNotNull(call);
        assertEquals(CallTypeEnum.IN, call.getType());
        assertEquals("075588880000", call.getPhone());
        assertEquals("027123456", call.getContext());
        assertEquals("trunk_115099999999999901", call.getChannelLine());
        verify(callInfoDao).save(call);
    }

    /** 坐席腿不得把分机号当线路写进来：非中继端点维持 NULL，保持原口径 */
    @Test
    void seatLegDoesNotFallBackToExtensionAsChannelLine() {
        AgiSupport support = inbound("1701234567.0102", "PJSIP/3001-00000bf5",
                "13800138000", Map.of());

        CallInfoDO call = recorder.begin(support, null);

        assertNotNull(call);
        assertNull(call.getChannelLine());
    }

    /** 变量优先：lineId 有值时不再走通道名反解 */
    @Test
    void explicitLineVariableWinsOverChannelNameFallback() {
        AgiSupport support = inbound("1701234567.0103", "PJSIP/trunk_115099999999999901-000015f7",
                "13800138000", Map.of(VariableNameEnum.LINE_ID.getName(), "trunk_888"));

        CallInfoDO call = recorder.begin(support, null);

        assertNotNull(call);
        assertEquals("trunk_888", call.getChannelLine());
    }

    @Test
    void validExtensionIsKeptAsIs() {
        AgiSupport support = agi("1701234567.0002", "PJSIP/3002-00000001", Map.of());

        CallInfoDO call = recorder.beginOutbound(support, "13800138000", "3002", null);

        assertNotNull(call);
        assertEquals("3002", call.getExtension());
        assertEquals("13800138000", call.getPhone());
    }

    @Test
    void phoneKeepsOnlyDialableChars() {
        AgiSupport support = agi("1701234567.0003", "PJSIP/3002-00000001", Map.of());

        CallInfoDO call = recorder.beginOutbound(support, "+86 138-0013-8000", "3002", null);

        assertNotNull(call);
        assertEquals("+8613800138000", call.getPhone());
    }

    @Test
    void blankPhoneBecomesNull() {
        AgiSupport support = agi("1701234567.0004", "PJSIP/3002-00000001", Map.of());

        CallInfoDO call = recorder.beginOutbound(support, "   ", "3002", null);

        assertNotNull(call);
        assertNull(call.getPhone());
    }

    @Test
    void skeletonCarriesRingStateAndLineId() {
        AgiSupport support = agi("1701234567.0005", "PJSIP/3002-00000001",
                Map.of(VariableNameEnum.RECORD_ID.getName(), "rec-abc"));

        EndpointsDO line = EndpointsDO.builder().id("88888888").build();
        CallInfoDO call = recorder.beginOutbound(support, "13800138000", "3002", line);

        assertNotNull(call);
        assertEquals(CallTypeEnum.OUT, call.getType());
        assertEquals(CallStateEnum.RING, call.getState());
        assertEquals(Boolean.FALSE, call.getIsTransfer());
        assertEquals("1701234567.0005", call.getLinkedId());
        assertEquals("rec-abc", call.getFileId());
        assertEquals("88888888", call.getChannelLine());
        assertNotNull(call.getCallTime());
    }

    /** 落库失败只告警：外呼不能因为写不了 CDR 就被打断 */
    @Test
    void saveFailureReturnsNullInsteadOfThrowing() {
        AgiSupport support = agi("1701234567.0006", "PJSIP/3002-00000001", Map.of());
        when(callInfoDao.save(any())).thenThrow(new IllegalStateException("db down"));

        assertNull(recorder.beginOutbound(support, "13800138000", "3002", null));
    }

    @Test
    void answeredCallGetsAnswerTimeAndNormalHangup() {
        String answer = "2026-11-27 19:24:48";
        AgiSupport support = variables(Map.of("DIALSTATUS", "ANSWER", "CDR(answer)", answer));
        CallInfoDO call = inProgress();

        recorder.finishOutbound(call, support, line("88888888"));

        assertEquals(CallStateEnum.HANG, call.getState());
        assertEquals(CallHangStateEnum.NORMALLY, call.getHangupState());
        assertEquals("agent", call.getHangupUser());
        assertEquals(DateUtil.parse(answer), call.getAnswerTime());
        assertNotNull(call.getHangupTime());
        verify(callInfoDao).updateById(call);
    }

    /** CDR(answer) 取不到时用 start + (duration - billsec) 反推，把振铃那段时间从通话时长里减掉 */
    @Test
    void answerTimeFallsBackToStartPlusRingDuration() {
        String start = "2026-11-27 19:24:48";
        AgiSupport support = variables(Map.of(
                "DIALSTATUS", "ANSWER",
                "CDR(start)", start,
                "CDR(duration)", "30",
                "CDR(billsec)", "8"));
        CallInfoDO call = inProgress();

        recorder.finishOutbound(call, support, line("88888888"));

        Date expected = new Date(DateUtil.parse(start).getTime() + 22L * 1000L);
        assertEquals(expected, call.getAnswerTime());
        assertEquals(CallHangStateEnum.NORMALLY, call.getHangupState());
    }

    /** 已接通但时间一个都拿不到时，宁可记成挂机时刻也不能记成未接，否则呼损统计虚高 */
    @Test
    void answeredWithoutAnyTimeIsStillNotUnanswered() {
        AgiSupport support = variables(Map.of("DIALSTATUS", "ANSWER"));
        CallInfoDO call = inProgress();

        recorder.finishOutbound(call, support, line("88888888"));

        assertNotNull(call.getAnswerTime());
        assertEquals(CallHangStateEnum.NORMALLY, call.getHangupState());
    }

    static Stream<Arguments> unansweredMatrix() {
        return Stream.of(
                Arguments.of("BUSY", CallHangStateEnum.BUSY),
                Arguments.of("busy", CallHangStateEnum.BUSY),
                Arguments.of("NOANSWER", CallHangStateEnum.NO_ANSWER),
                Arguments.of("CANCEL", CallHangStateEnum.REJECTED),
                Arguments.of("CHANUNAVAIL", CallHangStateEnum.EMPTY),
                Arguments.of("CONGESTION", CallHangStateEnum.EMPTY),
                Arguments.of("", CallHangStateEnum.UN_ANSWER),
                Arguments.of("UNKNOWN", CallHangStateEnum.UN_ANSWER)
        );
    }

    @ParameterizedTest(name = "DIALSTATUS={0} → {1}")
    @MethodSource("unansweredMatrix")
    void dialStatusMapsToHangupState(String dialStatus, CallHangStateEnum expected) {
        AgiSupport support = variables(Map.of("DIALSTATUS", dialStatus));
        CallInfoDO call = inProgress();

        recorder.finishOutbound(call, support, line("88888888"));

        assertNull(call.getAnswerTime());
        assertEquals(expected, call.getHangupState());
        assertEquals(CallStateEnum.HANG, call.getState());
    }

    /** 留言信箱/传真接起：电话是接通了但没跟真人说上话，按机器应答落库 */
    @Test
    void machineAnswerIsRecordedAsMachine() {
        AgiSupport support = variables(Map.of("DIALSTATUS", "ANSWER"));
        CallInfoDO call = inProgress();

        recorder.finishOutbound(call, support, line("88888888"), "MACHINE");

        assertEquals(CallHangStateEnum.MACHINE, call.getHangupState());
        assertEquals("MACHINE", call.getAmdStatus());
        assertNotNull(call.getAnswerTime());
        verify(callInfoDao).updateById(call);
    }

    @Test
    void faxAnswerIsRecordedAsMachine() {
        AgiSupport support = variables(Map.of("DIALSTATUS", "ANSWER"));
        CallInfoDO call = inProgress();

        recorder.finishOutbound(call, support, line("88888888"), "FAX");

        assertEquals(CallHangStateEnum.MACHINE, call.getHangupState());
        assertEquals("FAX", call.getAmdStatus());
    }

    /** 真人在接听时，AMD=HUMAN 不改变正常挂断的既有口径 */
    @Test
    void humanAnswerKeepsNormalHangup() {
        AgiSupport support = variables(Map.of("DIALSTATUS", "ANSWER"));
        CallInfoDO call = inProgress();

        recorder.finishOutbound(call, support, line("88888888"), "HUMAN");

        assertEquals(CallHangStateEnum.NORMALLY, call.getHangupState());
        assertEquals("HUMAN", call.getAmdStatus());
    }

    /** 没跑过 AMD（未接通/环境不支持）时保持空，不把未知误判成机器 */
    @Test
    void unansweredWithoutAmdKeepsExistingState() {
        AgiSupport support = variables(Map.of("DIALSTATUS", "NOANSWER"));
        CallInfoDO call = inProgress();

        recorder.finishOutbound(call, support, line("88888888"), null);

        assertEquals(CallHangStateEnum.NO_ANSWER, call.getHangupState());
        assertNull(call.getAmdStatus());
    }

    /** 线路对象都拿不到，说明这通外呼压根没线路可用，优先级高于 DIALSTATUS */
    @Test
    void missingLineWinsOverDialStatus() {
        AgiSupport support = variables(Map.of("DIALSTATUS", "BUSY"));
        CallInfoDO call = inProgress();

        recorder.finishOutbound(call, support, null);

        assertEquals(CallHangStateEnum.NOT_EXIST, call.getHangupState());
        assertNull(call.getAnswerTime());
    }

    @Test
    void nullCallIsNoop() {
        recorder.finishOutbound(null, mock(AgiSupport.class), line("88888888"));
        verifyNoInteractions(callInfoDao);
    }

    @Test
    void updateFailureDoesNotPropagate() {
        AgiSupport support = variables(Map.of("DIALSTATUS", "ANSWER"));
        CallInfoDO call = inProgress();
        when(callInfoDao.updateById(any())).thenThrow(new IllegalStateException("db down"));

        assertDoesNotThrow(() -> recorder.finishOutbound(call, support, line("88888888")));
        // 字段在 updateById 之前就写好了，落库失败也不该把这条记成未接
        assertNotNull(call.getAnswerTime());
        assertEquals(CallHangStateEnum.NORMALLY, call.getHangupState());
    }

    /** 呼入接通挂断：顺手补一条自动档案，坐席不用再切页登记 */
    @Test
    void answeredInboundAutoCreatesCustomer() {
        CallInfoDO call = new CallInfoDO()
                .setType(CallTypeEnum.IN)
                .setPhone("13800138000")
                .setLinkedId("1701234567.0009")
                .setAnswerTime(new Date());
        try (var tenant = mockStatic(TenantBroker.class)) {
            tenant.when(() -> TenantBroker.runAs(nullable(String.class), any())).thenAnswer(invocation -> {
                invocation.<TenantBroker.RunAs<String>>getArgument(1).run(invocation.getArgument(0));
                return null;
            });

            recorder.finish(call, false, null);

            verify(callCustomerService).autoCreateIfAbsent("13800138000");
        }
    }

    /** 外呼接通：按这通电话的租户落档案，AGI 线程本身没有租户上下文 */
    @Test
    void answeredOutboundAutoCreatesCustomerUnderCallTenant() {
        AgiSupport support = variables(Map.of("DIALSTATUS", "ANSWER"));
        CallInfoDO call = inProgress();
        call.setTenantCode("000001");
        try (var tenant = mockStatic(TenantBroker.class)) {
            tenant.when(() -> TenantBroker.runAs(nullable(String.class), any())).thenAnswer(invocation -> {
                invocation.<TenantBroker.RunAs<String>>getArgument(1).run(invocation.getArgument(0));
                return null;
            });

            recorder.finishOutbound(call, support, line("88888888"));

            tenant.verify(() -> TenantBroker.runAs(eq("000001"), any()));
            verify(callCustomerService).autoCreateIfAbsent("13800138000");
        }
    }

    /** 未接通的外呼不是客户，不建档，也不该碰租户切换 */
    @Test
    void unansweredOutboundSkipsAutoCreate() {
        AgiSupport support = variables(Map.of("DIALSTATUS", "NOANSWER"));
        CallInfoDO call = inProgress();

        recorder.finishOutbound(call, support, line("88888888"));

        assertNull(call.getAnswerTime());
        verifyNoInteractions(callCustomerService);
    }

    /** 内部通话的 phone 是分机号，建出来就是垃圾档案 */
    @Test
    void internalCallSkipsAutoCreate() {
        CallInfoDO call = new CallInfoDO()
                .setType(CallTypeEnum.INNER)
                .setPhone("3002")
                .setLinkedId("1701234567.0010")
                .setAnswerTime(new Date());

        recorder.finish(call, false, null);

        verifyNoInteractions(callCustomerService);
    }

    /** 宏在接通瞬间回传的结果先落库，收尾不能再把它覆盖成空（D-T56-04） */
    @Test
    void finishOutboundKeepsMacroAmdResult() {
        AgiSupport support = variables(Map.of("DIALSTATUS", "ANSWER"));
        CallInfoDO call = inProgress();
        call.setId(9L);
        when(callInfoDao.getById(9L)).thenReturn(new CallInfoDO().setId(9L).setAmdStatus("MACHINE"));

        recorder.finishOutbound(call, support, line("88888888"));

        assertEquals("MACHINE", call.getAmdStatus());
        assertEquals(CallHangStateEnum.MACHINE, call.getHangupState());
        verify(callInfoDao).updateById(call);
    }

    /** 接通即回传：不等挂断，通话中间的查询就能看到机器应答 */
    @Test
    void applyAmdResultPersistsImmediately() {
        CallInfoDO call = inProgress();

        recorder.applyAmdResult(call, "MACHINE");

        assertEquals("MACHINE", call.getAmdStatus());
        assertEquals(CallHangStateEnum.MACHINE, call.getHangupState());
        verify(callInfoDao).updateById(call);
    }

    @Test
    void applyAmdResultIgnoresBlankAndNullCall() {
        recorder.applyAmdResult(null, "HUMAN");
        recorder.applyAmdResult(inProgress(), "   ");

        verifyNoInteractions(callInfoDao);
    }

    /** 点击外呼链路已落过同一通（同 uniqueid）：AGI 复用既有话单，不新增第二条（O-T56-01） */
    @Test
    void beginOutboundReusesRecordWrittenByClickToCall() {
        AgiSupport support = agi("u-dup", "PJSIP/3001-00000001", Map.of());
        CallInfoDO existing = new CallInfoDO()
                .setId(9L)
                .setLinkedId("u-dup")
                .setPhone("13900000001")
                .setFileId("mix-0001");
        when(callInfoDao.getByLinkedId("u-dup")).thenReturn(existing);

        CallInfoDO reused = recorder.beginOutbound(support, "13900000001", "3001", line("88888888"));

        assertSame(existing, reused);
        verify(callInfoDao, never()).save(any());
        ArgumentCaptor<CallInfoDO> patch = ArgumentCaptor.forClass(CallInfoDO.class);
        verify(callInfoDao).updateById(patch.capture());
        // 只补空字段：线路来自本侧，先到者的号码与录音标识不被覆盖
        assertEquals("88888888", patch.getValue().getChannelLine());
        assertNull(patch.getValue().getFileId());
        assertEquals("13900000001", existing.getPhone());
    }

    /** 查重失败不能中断本次外呼：按新记录写（O-T56-01） */
    @Test
    void beginOutboundFallsBackToInsertWhenDuplicateQueryFails() {
        AgiSupport support = agi("u-err", "PJSIP/3001-00000001", Map.of());
        when(callInfoDao.getByLinkedId("u-err")).thenThrow(new IllegalStateException("db down"));

        CallInfoDO call = recorder.beginOutbound(support, "13900000001", "3001", null);

        assertNotNull(call);
        verify(callInfoDao).save(call);
    }

    /** 对侧呼叫控制链路已写过更精确的挂断方（user/坐席分机），本侧恒为 agent，只补空不覆盖 */
    @Test
    void finishOutboundDoesNotOverwritePreciseHangupUser() {
        CallInfoDO call = inProgress();
        call.setHangupUser("user");

        recorder.finishOutbound(call, variables(Map.of("DIALSTATUS", "ANSWER")), line("88888888"));

        assertEquals("user", call.getHangupUser());
        verify(callInfoDao).updateById(call);
    }

    private static CallInfoDO inProgress() {
        return new CallInfoDO()
                .setType(CallTypeEnum.OUT)
                .setPhone("13800138000")
                .setExtension("3002")
                .setLinkedId("1701234567.0001")
                .setState(CallStateEnum.RING);
    }

    private static EndpointsDO line(String id) {
        return EndpointsDO.builder().id(id).build();
    }

    /** 拨号前：通道、uniqueid、录音标识都从 AGI 通道读 */
    private static AgiSupport agi(String uniqueId, String channelName, Map<String, String> variables) {
        AgiSupport support = mock(AgiSupport.class);
        AgiChannel channel = mock(AgiChannel.class);
        when(channel.getName()).thenReturn(channelName);
        when(support.channel()).thenReturn(channel);
        when(support.getUniqueId()).thenReturn(uniqueId);
        when(support.getVariable(any())).thenAnswer(invocation -> variables.get((String) invocation.getArgument(0)));
        return support;
    }

    /** 挂机后：只读 CDR 变量 */
    private static AgiSupport variables(Map<String, String> variables) {
        AgiSupport support = mock(AgiSupport.class);
        Map<String, String> copy = new HashMap<>(variables);
        when(support.getVariable(any())).thenAnswer(invocation -> copy.get((String) invocation.getArgument(0)));
        return support;
    }

    /** 呼入：带 FastAGI request（主叫/DNID），用于 {@code begin} 的落库口径 */
    private static AgiSupport inbound(String uniqueId, String channelName, String callerId,
                                      Map<String, String> variables) {
        AgiSupport support = agi(uniqueId, channelName, variables);
        AgiRequest request = mock(AgiRequest.class);
        when(request.getCallerIdNumber()).thenReturn(callerId);
        when(request.getDnid()).thenReturn("027123456");
        when(support.request()).thenReturn(request);
        return support;
    }
}
