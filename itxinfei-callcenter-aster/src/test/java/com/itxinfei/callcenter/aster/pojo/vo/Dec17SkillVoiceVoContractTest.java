package com.itxinfei.callcenter.aster.pojo.vo;

import com.itxinfei.callcenter.aster.constants.FullBusyTypeEnum;
import com.itxinfei.callcenter.aster.constants.OverflowTypeEnum;
import com.itxinfei.callcenter.aster.constants.SkillStrategyEnum;
import com.itxinfei.callcenter.aster.constants.VoicePurposeEnum;
import com.itxinfei.callcenter.aster.dbs.entity.media.CallVoiceFileDO;
import com.itxinfei.callcenter.aster.dbs.entity.skill.CallSkillGroupDO;
import com.itxinfei.callcenter.aster.pojo.vo.media.VoiceFileVO;
import com.itxinfei.callcenter.aster.pojo.vo.skill.SkillGroupVO;
import com.itxinfei.callcenter.aster.service.impl.CallSkillGroupServiceImpl;
import com.itxinfei.callcenter.aster.service.impl.CallVoiceFileServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * DEC-17 出参契约：技能组、语音文件改造后，出参不得再带基类内部字段。
 *
 * <p>本批覆盖 {@code /skill/page}、{@code /skill/list}、{@code /skill/{id}}、
 * {@code /voice/page}、{@code /voice/list}、{@code /voice/{id}} 六个原来裸返实体的接口。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
class Dec17SkillVoiceVoContractTest {

    /**
     * 基类 TenantEntity 上属于「内部口径」的字段，一律不得出现在对外出参里。
     */
    private static final String[] INTERNAL_FIELDS = {
            "tenantCode", "createOrg", "updateUser", "updateTime", "deleteTime", "params"
    };

    /** 技能组出参的白名单字段 */
    private static final String[] SKILL_KEYS = {
            "id", "name", "queueName", "strategyType", "fullBusyType", "overflowType",
            "overflowValue", "timeOut", "queueLength", "queueVoice", "musiconhold",
            "agentVoice", "description", "enabled"
    };

    /** 语音文件出参的白名单字段 */
    private static final String[] VOICE_KEYS = {
            "id", "name", "fileId", "duration", "format", "purpose", "enabled"
    };

    private final ObjectMapper json = new ObjectMapper();

    @Test
    void skillGroupVONeverLeaksTenantInternals() throws Exception {
        SkillGroupVO vo = new SkillGroupVO();
        vo.setId(1L);
        vo.setName("售前组");
        vo.setQueueName("xf_a1b2c3d4");
        vo.setStrategyType(SkillStrategyEnum.ROUND_ROBIN);
        vo.setFullBusyType(FullBusyTypeEnum.OVERFLOW);
        vo.setOverflowType(OverflowTypeEnum.SKILL_GROUP);
        vo.setOverflowValue("12");
        vo.setTimeOut(60);
        vo.setQueueLength(50);
        vo.setQueueVoice(3L);
        vo.setMusiconhold("httpMusic");
        vo.setAgentVoice(4L);
        vo.setDescription("官网进线");
        vo.setEnabled(Boolean.TRUE);

        assertKeysAndNoInternals("技能组", json.writeValueAsString(vo), SKILL_KEYS);
    }

    @Test
    void voiceFileVONeverLeaksTenantInternals() throws Exception {
        VoiceFileVO vo = new VoiceFileVO();
        vo.setId(2L);
        vo.setName("欢迎语");
        vo.setFileId(88L);
        vo.setDuration(3200);
        vo.setFormat("wav");
        vo.setPurpose(VoicePurposeEnum.QUEUE);
        vo.setEnabled(Boolean.TRUE);

        assertKeysAndNoInternals("语音文件", json.writeValueAsString(vo), VOICE_KEYS);
    }

    /** 映射转换：三个队列策略枚举与用途枚举要保留数字口径，队列配置字段不能丢 */
    @Test
    void mappingKeepsBusinessFieldsOnly() {
        CallSkillGroupServiceImpl skillService = new CallSkillGroupServiceImpl(
                null, null, null, null, null, null, null);
        CallSkillGroupDO group = new CallSkillGroupDO()
                .setId(1L)
                .setName("售前组")
                .setQueueName("xf_a1b2c3d4")
                .setStrategyType(SkillStrategyEnum.ROUND_ROBIN)
                .setFullBusyType(FullBusyTypeEnum.OVERFLOW)
                .setOverflowType(OverflowTypeEnum.SKILL_GROUP)
                .setOverflowValue("PJSIP/13800000000@trunk1")
                .setMusiconhold("default")
                .setQueueLength(80)
                .setEnabled(Boolean.FALSE);
        SkillGroupVO groupVO = (SkillGroupVO) ReflectionTestUtils.invokeMethod(skillService, "toVO", group);

        assertEquals(SkillStrategyEnum.ROUND_ROBIN, groupVO.getStrategyType());
        assertEquals(FullBusyTypeEnum.OVERFLOW, groupVO.getFullBusyType());
        assertEquals(OverflowTypeEnum.SKILL_GROUP, groupVO.getOverflowType(), "溢出策略枚举语义不能丢");
        assertTrue(groupVO.getOverflowValue().contains("PJSIP/"), "转外线拨号串是运营配置，不能丢");
        assertEquals(Integer.valueOf(80), groupVO.getQueueLength());

        try {
            String body = json.writeValueAsString(groupVO);
            assertTrue(body.contains("\"strategyType\":1"), "分配策略仍是数字口径：" + body);
            assertTrue(body.contains("\"overflowType\":2"), "溢出策略仍是数字口径：" + body);
        } catch (Exception e) {
            throw new AssertionError(e);
        }

        CallVoiceFileServiceImpl voiceService = new CallVoiceFileServiceImpl(null, null, null);
        CallVoiceFileDO file = new CallVoiceFileDO()
                .setId(2L)
                .setName("排队音")
                .setFileId(88L)
                .setFormat("mp3")
                .setPurpose(VoicePurposeEnum.QUEUE)
                .setDuration(1500);
        VoiceFileVO fileVO = (VoiceFileVO) ReflectionTestUtils.invokeMethod(voiceService, "toVO", file);

        assertEquals(VoicePurposeEnum.QUEUE, fileVO.getPurpose(), "用途枚举语义不能丢");
        assertEquals(Long.valueOf(88L), fileVO.getFileId(), "对象存储文件ID不能丢");
        assertEquals(Integer.valueOf(1500), fileVO.getDuration());
        try {
            String body = json.writeValueAsString(fileVO);
            assertTrue(body.contains("\"purpose\":1"), "用途仍是数字口径：" + body);
        } catch (Exception e) {
            throw new AssertionError(e);
        }

        assertFalse(hasDeclaredField(SkillGroupVO.class, "tenantCode"), "出参不带租户内部口径");
        assertFalse(hasDeclaredField(SkillGroupVO.class, "createTime"), "出参不带基类审计字段");
        assertFalse(hasDeclaredField(VoiceFileVO.class, "updateUser"), "出参不带更新人内部口径");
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
