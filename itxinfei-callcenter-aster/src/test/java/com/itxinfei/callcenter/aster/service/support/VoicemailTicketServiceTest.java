package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.aster.constants.CallHangStateEnum;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 机器应答判定：AMD 结果或挂机结果任一为 MACHINE 即算，历史数据两边可能不同步。
 */
class VoicemailTicketServiceTest {

    private static CallInfoDO call(String amdStatus, CallHangStateEnum hangupState) {
        CallInfoDO call = new CallInfoDO();
        call.setAmdStatus(amdStatus);
        call.setHangupState(hangupState);
        return call;
    }

    @Test
    void amdMachineOnly() {
        // AMD 判机器，但线路商挂机原因被回写成正常（ historical 常见）
        assertTrue(VoicemailTicketService.isMachineAnswer(call("MACHINE", CallHangStateEnum.NORMALLY)));
    }

    @Test
    void hangupMachineOnly() {
        // AMD 没给出结果，挂机回写按机器应答
        assertTrue(VoicemailTicketService.isMachineAnswer(call(null, CallHangStateEnum.MACHINE)));
    }

    @Test
    void amdLowerCaseCounts() {
        // amd_status 是字符串，大小写不应影响判定
        assertTrue(VoicemailTicketService.isMachineAnswer(call("machine", CallHangStateEnum.NORMALLY)));
    }

    @Test
    void humanAnswerNotMachine() {
        assertFalse(VoicemailTicketService.isMachineAnswer(call("HUMAN", CallHangStateEnum.NORMALLY)));
    }

    @Test
    void emptyFieldsNotMachine() {
        assertFalse(VoicemailTicketService.isMachineAnswer(call(null, null)));
        assertFalse(VoicemailTicketService.isMachineAnswer(call("", null)));
    }

    @Test
    void nullCallNotMachine() {
        assertFalse(VoicemailTicketService.isMachineAnswer(null));
    }
}
