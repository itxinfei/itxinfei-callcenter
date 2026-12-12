package com.itxinfei.callcenter.aster.listener;

import com.itxinfei.callcenter.aster.constants.CallHangStateEnum;
import com.itxinfei.callcenter.aster.dbs.dao.ivr.mapper.OutTaskCallMapper;
import org.asteriskjava.manager.event.HangupEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 外呼挂机回写：机器应答的「假接通」必须按 MACHINE 落结果码，否则重呼与接通率全被污染。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("OutboundTaskCallListener 外呼挂机结果回写")
class OutboundTaskCallListenerTest {

    @Mock
    private OutTaskCallMapper outTaskCallMapper;

    private OutboundTaskCallListener listener;

    @BeforeEach
    void setUp() {
        listener = new OutboundTaskCallListener(outTaskCallMapper);
    }

    @Test
    @DisplayName("正常挂机按 Asterisk cause 写 1000")
    void writesNormalResult() {
        when(outTaskCallMapper.selectPlayingIdByLinkedId("L-1")).thenReturn(1L);

        listener.onHangup(hangup(16, "L-1"));

        verify(outTaskCallMapper).finishCall(1L, CallHangStateEnum.NORMALLY.getValue());
    }

    @Test
    @DisplayName("call_info 已判机器应答时强制写 1003")
    void overridesWithMachineResult() {
        when(outTaskCallMapper.selectPlayingIdByLinkedId("L-1")).thenReturn(1L);
        when(outTaskCallMapper.selectHangupStateByLinkedId("L-1"))
                .thenReturn(CallHangStateEnum.MACHINE.getValue());

        listener.onHangup(hangup(16, "L-1"));

        verify(outTaskCallMapper).finishCall(1L, CallHangStateEnum.MACHINE.getValue());
    }

    @Test
    @DisplayName("查不到拨打中记录时不写库")
    void skipsUnknownChannel() {
        when(outTaskCallMapper.selectPlayingIdByLinkedId("L-x")).thenReturn(null);

        listener.onHangup(hangup(16, "L-x"));

        verify(outTaskCallMapper, never()).finishCall(anyLong(), anyInt());
    }

    private HangupEvent hangup(int cause, String linkedId) {
        HangupEvent event = new HangupEvent(new Object());
        event.setCause(cause);
        event.setLinkedId(linkedId);
        event.setUniqueId(linkedId);
        return event;
    }
}
