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

    private static CallControlCallVO originating(String callId, String linkedId) {
        CallControlCallVO call = base(callId, linkedId);
        call.setStatus(CallControlServiceImpl.STATUS_ORIGINATING);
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
