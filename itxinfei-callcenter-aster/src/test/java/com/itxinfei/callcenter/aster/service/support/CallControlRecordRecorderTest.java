package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.aster.constants.CallHangStateEnum;
import com.itxinfei.callcenter.aster.constants.CallOutTypeEnum;
import com.itxinfei.callcenter.aster.constants.CallStateEnum;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallInfoDao;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.pojo.vo.call.CallControlCallVO;
import com.itxinfei.callcenter.aster.service.impl.CallControlServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 点击外呼话单的幂等合并（O-T56-01）：同一通被 AMI 事件链路与 callout.agi 各写一次时只留一条。
 */
@ExtendWith(MockitoExtension.class)
class CallControlRecordRecorderTest {

    @Mock
    private CallInfoDao callInfoDao;

    @Mock
    private CallEventPublisher callEventPublisher;

    private CallControlRecordRecorder recorder;

    @BeforeEach
    void setUp() {
        // 直接执行器：事件同步落库，断言无需等待线程池
        recorder = new CallControlRecordRecorder(callInfoDao, callEventPublisher, Runnable::run);
    }

    /** AGI 链路先落了同一通（同 uniqueid）：复用既有话单并补齐空字段，不新增第二条 */
    @Test
    void reusesExistingRecordWhenAgiChainWroteFirst() {
        CallInfoDO existing = new CallInfoDO()
                .setId(5L)
                .setLinkedId("u-1")
                .setPhone("13900000001")
                .setOutType(CallOutTypeEnum.OUT);
        when(callInfoDao.getByLinkedId("u-1")).thenReturn(existing);

        recorder.onEvent(originating("call-1", "u-1"));

        verify(callInfoDao, never()).save(any());
        ArgumentCaptor<CallInfoDO> patch = ArgumentCaptor.forClass(CallInfoDO.class);
        verify(callInfoDao).updateById(patch.capture());
        // 只补空字段：分机与录音标识来自本侧事件；先到者的号码与呼出方式不被改写
        assertEquals("3001", patch.getValue().getExtension());
        assertEquals("rec-24hex", patch.getValue().getFileId());
        assertNull(patch.getValue().getOutType());
        assertEquals(CallOutTypeEnum.OUT, existing.getOutType());
        assertEquals("13900000001", existing.getPhone());
        // 复用不再发 begin 事件，避免前端重复弹一次通话提示
        verify(callEventPublisher, never()).publish(eq("call.begin"), any(), any());
    }

    /** 没有既有记录：正常新增，口径仍是网页外呼 OUT_WEB + RING */
    @Test
    void insertsNewRecordWhenNothingExists() {
        when(callInfoDao.getByLinkedId("u-2")).thenReturn(null);

        recorder.onEvent(originating("call-2", "u-2"));

        ArgumentCaptor<CallInfoDO> saved = ArgumentCaptor.forClass(CallInfoDO.class);
        verify(callInfoDao).save(saved.capture());
        assertEquals(CallOutTypeEnum.OUT_WEB, saved.getValue().getOutType());
        assertEquals(CallStateEnum.RING, saved.getValue().getState());
        assertEquals("13900000001", saved.getValue().getPhone());
        assertEquals("u-2", saved.getValue().getLinkedId());
        verify(callEventPublisher).publish(eq("call.begin"), any(), any());
    }

    /** 无主会话（拿不到被叫）不落库，连查重都不做 */
    @Test
    void skipsOrphanSessionWithoutTarget() {
        CallControlCallVO call = originating("call-3", "u-3");
        call.setTarget(null);

        recorder.onEvent(call);

        verifyNoInteractions(callInfoDao);
    }

    /** 查重失败只告警，仍按新记录写，不能把通话本身带崩 */
    @Test
    void fallsBackToInsertWhenDuplicateQueryFails() {
        when(callInfoDao.getByLinkedId("u-4")).thenThrow(new IllegalStateException("db down"));

        recorder.onEvent(originating("call-4", "u-4"));

        verify(callInfoDao).save(any());
    }

    /** 机器应答是对侧链路的精确结论，收尾不能被「接通过没有」的粗口径覆盖 */
    @Test
    void finishKeepsMachineHangupState() {
        when(callInfoDao.getByLinkedId("u-5")).thenReturn(null);
        recorder.onEvent(originating("call-5", "u-5"));
        ArgumentCaptor<CallInfoDO> saved = ArgumentCaptor.forClass(CallInfoDO.class);
        verify(callInfoDao).save(saved.capture());
        saved.getValue().setHangupState(CallHangStateEnum.MACHINE).setAnswerTime(new Date());

        recorder.onEvent(hungup("call-5", "u-5"));

        ArgumentCaptor<CallInfoDO> updated = ArgumentCaptor.forClass(CallInfoDO.class);
        verify(callInfoDao).updateById(updated.capture());
        assertEquals(CallHangStateEnum.MACHINE, updated.getValue().getHangupState());
        assertEquals(CallStateEnum.HANG, updated.getValue().getState());
        assertEquals("user", updated.getValue().getHangupUser());
    }

    /**
     * 首插延后（O-T56-01 残余并发窗口的闭合手段）：ORIGINATING 没带 uniqueid 时既不落库也不查重，
     * 等带 uniqueid 的事件再落，让本链路与外呼 AGI 链路按 linked_id 合并成一条。
     */
    @Test
    void defersInsertUntilLinkedIdArrives() {
        recorder.onEvent(originating("call-9", null));
        // 延后期间连查重都不做：此刻若 AGI 链路先到，它那条就是唯一记录
        verifyNoInteractions(callInfoDao);

        CallInfoDO agi = new CallInfoDO()
                .setId(9L)
                .setLinkedId("u-9")
                .setPhone("13900000001")
                .setOutType(CallOutTypeEnum.OUT);
        when(callInfoDao.getByLinkedId("u-9")).thenReturn(agi);
        recorder.onEvent(answered("call-9", "u-9"));

        // 复用而非新增；updateById 会有两次（mergeInto 补字段 + answer 续写状态），故至少一次即可
        verify(callInfoDao, never()).save(any());
        ArgumentCaptor<CallInfoDO> updated = ArgumentCaptor.forClass(CallInfoDO.class);
        verify(callInfoDao, org.mockito.Mockito.atLeastOnce()).updateById(updated.capture());
        assertEquals(9L, updated.getAllValues().get(0).getId());
        assertEquals(CallStateEnum.ANSWER, agi.getState());
    }

    /** uniqueid 到应答才就绪：那时正常落库，口径仍是网页外呼 OUT_WEB */
    @Test
    void insertsAtAnswerWhenOriginatingHadNoLinkedId() {
        when(callInfoDao.getByLinkedId("u-10")).thenReturn(null);

        recorder.onEvent(originating("call-10", null));
        recorder.onEvent(answered("call-10", "u-10"));

        ArgumentCaptor<CallInfoDO> saved = ArgumentCaptor.forClass(CallInfoDO.class);
        verify(callInfoDao).save(saved.capture());
        assertEquals("u-10", saved.getValue().getLinkedId());
        assertEquals("13900000001", saved.getValue().getPhone());
        // captor 持有的是同一个对象，answer 随后把它续写成接听态
        assertEquals(CallStateEnum.ANSWER, saved.getValue().getState());
    }

    /** 整通都拿不到 uniqueid 的极端情况：收尾仍会兜底落库，不丢单（linked_id 记空） */
    @Test
    void fallsBackToInsertAtFinishWhenNoLinkedIdEver() {
        recorder.onEvent(originating("call-11", null));
        recorder.onEvent(hungup("call-11", null));

        ArgumentCaptor<CallInfoDO> saved = ArgumentCaptor.forClass(CallInfoDO.class);
        verify(callInfoDao).save(saved.capture());
        assertNull(saved.getValue().getLinkedId());
        assertEquals(CallStateEnum.HANG, saved.getValue().getState());
    }

    private static CallControlCallVO originating(String callId, String linkedId) {
        CallControlCallVO call = base(callId, linkedId);
        call.setStatus(CallControlServiceImpl.STATUS_ORIGINATING);
        return call;
    }

    private static CallControlCallVO answered(String callId, String linkedId) {
        CallControlCallVO call = base(callId, linkedId);
        call.setStatus(CallControlServiceImpl.STATUS_ANSWERED);
        call.setAnsweredAt(LocalDateTime.now());
        return call;
    }

    private static CallControlCallVO hungup(String callId, String linkedId) {
        CallControlCallVO call = base(callId, linkedId);
        call.setStatus(CallControlServiceImpl.STATUS_HUNGUP);
        call.setClosedBy("user");
        call.setHangupCauseText("16");
        return call;
    }

    private static CallControlCallVO base(String callId, String linkedId) {
        CallControlCallVO call = new CallControlCallVO();
        call.setCallId(callId);
        call.setSeatId(1L);
        call.setSeatNo("s1");
        call.setExtension("3001");
        call.setAgentChannel("PJSIP/3001-00000001");
        call.setTarget("13900000001");
        call.setLinkedId(linkedId);
        call.setFileId("rec-24hex");
        call.setCreatedAt(LocalDateTime.now());
        return call;
    }
}
