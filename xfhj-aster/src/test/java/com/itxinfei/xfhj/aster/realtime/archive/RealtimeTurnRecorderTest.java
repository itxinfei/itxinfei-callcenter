package com.itxinfei.xfhj.aster.realtime.archive;

import com.itxinfei.xfhj.aster.dbs.dao.realtime.CallRealtimeTurnDao;
import com.itxinfei.xfhj.aster.dbs.entity.realtime.CallRealtimeTurnDO;
import com.itxinfei.xfhj.aster.realtime.intercept.TurnContext;
import com.itxinfei.xfhj.aster.realtime.model.RealtimeSessionConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

/**
 * 轮次留档字段口径：正常轮次、空轮次跳过、超长截断、缺关联仍记录。
 */
class RealtimeTurnRecorderTest {

    private CallRealtimeTurnDao turnDao;
    private RealtimeTurnRecorder recorder;
    private TurnContext context;

    @BeforeEach
    void setUp() {
        turnDao = mock(CallRealtimeTurnDao.class);
        recorder = new RealtimeTurnRecorder(turnDao);
        RealtimeSessionConfig config = new RealtimeSessionConfig().setAgentId(7L);
        context = new TurnContext(config, "PJSIP/1000-00000001");
        context.attr(RealtimeTurnRecorder.ATTR_LINKED_ID, "17600000000.123");
        context.beginTurn();
    }

    @Test
    void recordsNormalTurn() {
        context.setUserText("我想查一下物流");
        context.setBotText("好的，请提供运单号。");

        recorder.afterTurn(context);

        ArgumentCaptor<CallRealtimeTurnDO> captor = ArgumentCaptor.forClass(CallRealtimeTurnDO.class);
        verify(turnDao, timeout(2000)).save(captor.capture());
        CallRealtimeTurnDO saved = captor.getValue();
        assertEquals(7L, saved.getAgentId());
        assertEquals("17600000000.123", saved.getLinkedId());
        assertEquals("PJSIP/1000-00000001", saved.getChannelName());
        assertEquals(1, saved.getSeq());
        assertEquals("我想查一下物流", saved.getUserText());
        assertEquals("好的，请提供运单号。", saved.getBotText());
        assertFalse(saved.getInterrupted());
    }

    @Test
    void marksInterruptedTurn() {
        context.setBotText("已生成但被截断的回复");
        context.setInterrupted(true);

        recorder.afterTurn(context);

        ArgumentCaptor<CallRealtimeTurnDO> captor = ArgumentCaptor.forClass(CallRealtimeTurnDO.class);
        verify(turnDao, timeout(2000)).save(captor.capture());
        assertTrue(captor.getValue().getInterrupted());
    }

    @Test
    void skipsTurnWithoutAnyText() {
        recorder.afterTurn(context);

        verify(turnDao, never()).save(any());
    }

    @Test
    void truncatesOversizedTextToColumnLimit() {
        context.setUserText("客".repeat(2500));
        context.setBotText("服".repeat(4500));

        recorder.afterTurn(context);

        ArgumentCaptor<CallRealtimeTurnDO> captor = ArgumentCaptor.forClass(CallRealtimeTurnDO.class);
        verify(turnDao, timeout(2000)).save(captor.capture());
        assertEquals(2000, captor.getValue().getUserText().length());
        assertEquals(4000, captor.getValue().getBotText().length());
    }

    @Test
    void missingLinkedIdStillRecorded() {
        TurnContext bare = new TurnContext(new RealtimeSessionConfig().setAgentId(9L), "PJSIP/1000-00000002");
        bare.beginTurn();
        bare.setUserText("你好");

        recorder.afterTurn(bare);

        ArgumentCaptor<CallRealtimeTurnDO> captor = ArgumentCaptor.forClass(CallRealtimeTurnDO.class);
        verify(turnDao, timeout(2000)).save(captor.capture());
        assertNull(captor.getValue().getLinkedId());
        assertEquals(9L, captor.getValue().getAgentId());
    }
}
