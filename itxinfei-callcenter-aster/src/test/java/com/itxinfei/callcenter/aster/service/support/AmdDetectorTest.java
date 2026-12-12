package com.itxinfei.callcenter.aster.service.support;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * AMD 结果识别：留言信箱/传真不算真人，检测失败不能误判成机器。
 */
class AmdDetectorTest {

    @Test
    void normalizesOfficialAsteriskValues() {
        assertEquals("MACHINE", AmdDetector.normalize("MACHINE"));
        assertEquals("FAX", AmdDetector.normalize("FAX"));
        assertEquals("HUMAN", AmdDetector.normalize("HUMAN"));
        assertEquals("UNKNOWN", AmdDetector.normalize("UNKNOWN"));
    }

    @Test
    void trimsAndUpperCasesRawValue() {
        assertEquals("MACHINE", AmdDetector.normalize(" machine "));
        assertEquals("HUMAN", AmdDetector.normalize("human"));
    }

    /** 部分线路商把自定义文本塞进 AMDSTATUS，带关键字的照样认出来 */
    @Test
    void recognizesVendorCustomText() {
        assertTrue(AmdDetector.isMachine(AmdDetector.normalize("AMD_MAILBOX_MACHINE_DETECTED")));
        assertTrue(AmdDetector.isMachine(AmdDetector.normalize("fax-machine")));
    }

    @Test
    void blankMeansNotDetected() {
        assertNull(AmdDetector.normalize(null));
        assertNull(AmdDetector.normalize("   "));
    }

    @Test
    void machineVerdictOnlyForMachineAndFax() {
        assertTrue(AmdDetector.isMachine("MACHINE"));
        assertTrue(AmdDetector.isMachine("FAX"));
        assertFalse(AmdDetector.isMachine("HUMAN"));
        assertFalse(AmdDetector.isMachine(null));
    }
}
