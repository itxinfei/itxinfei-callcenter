package com.itxinfei.callcenter.aster.pojo.vo;

import com.itxinfei.callcenter.aster.constants.SkillHookPointEnum;
import com.itxinfei.callcenter.aster.constants.SkillTypeEnum;
import com.itxinfei.callcenter.aster.dbs.entity.agent.AgentKnowledgeDO;
import com.itxinfei.callcenter.aster.dbs.entity.agent.AgentProfileDO;
import com.itxinfei.callcenter.aster.dbs.entity.agent.AgentSkillDO;
import com.itxinfei.callcenter.aster.dbs.entity.variable.VariableDO;
import com.itxinfei.callcenter.aster.pojo.dto.VariableInfoDTO;
import com.itxinfei.callcenter.aster.pojo.vo.agent.AgentDetailVO;
import com.itxinfei.callcenter.aster.pojo.vo.agent.AgentKnowledgeVO;
import com.itxinfei.callcenter.aster.pojo.vo.agent.AgentProfileVO;
import com.itxinfei.callcenter.aster.pojo.vo.skill.AgentSkillVO;
import com.itxinfei.callcenter.aster.pojo.vo.variable.VariableVO;
import com.itxinfei.callcenter.aster.service.impl.AgentKnowledgeServiceImpl;
import com.itxinfei.callcenter.aster.service.impl.AgentProfileServiceImpl;
import com.itxinfei.callcenter.aster.service.impl.AgentSkillServiceImpl;
import com.itxinfei.callcenter.aster.service.impl.VariableServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;

import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * DEC-17 智能体域出参契约：知识库 / 画像 / 技能 / 变量四个详情（外加画像分页）由裸返 DO 改 VO，
 * 基类内部字段不得再出现；变量 headers/forms 按掩码回显且「提交仍是掩码即视为未改」。
 *
 * @author itxinfei（心飞为你飞）
 */
class Dec17AgentVoContractTest {

    /** 基类 TenantEntity 的内部口径字段，一律不得出现在对外出参里 */
    private static final String[] INTERNAL_FIELDS = {
            "tenantCode", "createOrg", "createUser", "updateUser", "updateTime", "deleteTime", "params"
    };

    private static final String[] KNOWLEDGE_KEYS = {
            "id", "agentId", "code", "name", "description", "triggerType", "source", "searchConfig",
            "triggerConfig", "similarity", "topNumber", "searchMode", "enabled", "createTime",
            // 显式声明的字典翻译容器，与 DictVO 同口径（DictBindInterceptor 靠它回填 @Dict 译文）
            "params"
    };

    private static final String[] PROFILE_KEYS = {
            "id", "title", "template", "enabled", "name", "createTime"
    };

    private static final String[] SKILL_KEYS = {
            "id", "agentId", "skillName", "skillCode", "description", "skillType", "hookPoint",
            "conditionJson", "actionJson", "orderNo", "enabled", "createTime"
    };

    private static final String[] VARIABLE_KEYS = {
            "id", "name", "url", "method", "headers", "forms", "variableInfo", "status", "createTime"
    };

    private final ObjectMapper json = new ObjectMapper();

    @Test
    void agentVosNeverLeakTenantInternals() throws Exception {
        AgentKnowledgeVO knowledge = new AgentKnowledgeVO();
        knowledge.setId(1L);
        knowledge.setName("退款政策");

        AgentProfileVO profile = new AgentProfileVO();
        profile.setId(2L);
        profile.setTitle("会员画像");

        AgentSkillVO skill = new AgentSkillVO();
        skill.setId(3L);
        skill.setSkillName("查订单");
        skill.setSkillType(SkillTypeEnum.FUNCTION);

        VariableVO variable = new VariableVO();
        variable.setId(4L);
        variable.setName("订单接口");

        for (Object vo : List.of(knowledge, profile, skill, variable)) {
            String body = json.writeValueAsString(vo);
            for (String field : INTERNAL_FIELDS) {
                // params 在 AgentKnowledgeVO 上是显式声明的字典翻译容器（非基类继承），属白名单豁免
                if (vo instanceof AgentKnowledgeVO && "params".equals(field)) {
                    continue;
                }
                assertFalse(body.contains("\"" + field + "\""),
                        vo.getClass().getSimpleName() + " 不应包含基类内部字段 " + field + "，实际：" + body);
            }
        }
    }

    @Test
    void agentVoKeysMatchWhitelist() throws Exception {
        assertEquals(Set.of(KNOWLEDGE_KEYS), keys(json.writeValueAsString(new AgentKnowledgeVO())));
        assertEquals(Set.of(PROFILE_KEYS), keys(json.writeValueAsString(new AgentProfileVO())));
        assertEquals(Set.of(SKILL_KEYS), keys(json.writeValueAsString(new AgentSkillVO())));
        assertEquals(Set.of(VARIABLE_KEYS), keys(json.writeValueAsString(new VariableVO())));
    }

    /** 变量详情：headers/forms 的值必须打码，明文不得进响应 */
    @Test
    void variableDetailMasksHeaderAndFormValues() {
        VariableDO row = new VariableDO();
        row.setId(7L);
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Authorization", "Bearer abcdefghijklmnopqrstuvwxyz");
        row.setHeaders(headers);
        Map<String, Object> forms = new LinkedHashMap<>();
        forms.put("token", "1234567890123456");
        row.setForms(forms);

        VariableServiceImpl service = new VariableServiceImpl(null, null, null);
        VariableVO vo = (VariableVO) ReflectionTestUtils.invokeMethod(service, "toVO", row);

        assertEquals("Bea****wxyz", vo.getHeaders().get("Authorization"));
        assertNotEquals("Bearer abcdefghijklmnopqrstuvwxyz", vo.getHeaders().get("Authorization"));
        assertTrue(String.valueOf(vo.getForms().get("token")).contains("****"), "请求参数值应打码");
        assertNotEquals("1234567890123456", String.valueOf(vo.getForms().get("token")));
    }

    /** 掩码回显保护：提交内容仍是掩码值 → 判定未修改；改了任何一项 → 判定已修改 */
    @Test
    void maskedSubmitIsRecognizedAsUnchanged() {
        VariableServiceImpl service = new VariableServiceImpl(null, null, null);

        Map<String, String> originalHeaders = new LinkedHashMap<>();
        originalHeaders.put("Authorization", "Bearer abcdefghijklmnopqrstuvwxyz");
        Map<String, String> maskedHeaders = new LinkedHashMap<>();
        maskedHeaders.put("Authorization", "Bea****wxyz");
        assertTrue((Boolean) ReflectionTestUtils.invokeMethod(service, "isMaskedStringCopy", originalHeaders, maskedHeaders));
        maskedHeaders.put("Authorization", "Bea****abcd");
        assertFalse((Boolean) ReflectionTestUtils.invokeMethod(service, "isMaskedStringCopy", originalHeaders, maskedHeaders));

        Map<String, Object> originalForms = new LinkedHashMap<>();
        originalForms.put("token", "1234567890123456");
        Map<String, Object> maskedForms = new LinkedHashMap<>();
        maskedForms.put("token", "123****3456");
        assertTrue((Boolean) ReflectionTestUtils.invokeMethod(service, "isMaskedObjectCopy", originalForms, maskedForms));
        maskedForms.put("token", "999****3456");
        assertFalse((Boolean) ReflectionTestUtils.invokeMethod(service, "isMaskedObjectCopy", originalForms, maskedForms));

        // 显式清空也是「改了」，不能被掩码保护误判为未修改
        assertFalse((Boolean) ReflectionTestUtils.invokeMethod(service, "isMaskedStringCopy", originalHeaders, Map.of()));
    }

    /** DO→VO 映射只带白名单字段，枚举与 JSON 配置类型原样保留 */
    @Test
    void agentMappingKeepsBusinessFieldsOnly() {
        AgentKnowledgeDO kb = new AgentKnowledgeDO();
        kb.setId(11L);
        kb.setName("退款政策");
        kb.setSimilarity(0.6D);
        AgentKnowledgeVO kbVO = (AgentKnowledgeVO) ReflectionTestUtils.invokeMethod(
                new AgentKnowledgeServiceImpl(null, null, null, null), "toVO", kb);
        assertEquals(11L, kbVO.getId());
        assertEquals("退款政策", kbVO.getName());
        assertEquals(0.6D, kbVO.getSimilarity());

        AgentProfileDO profile = new AgentProfileDO();
        profile.setId(12L);
        profile.setTemplate("您好 ${变量1.姓名}");
        AgentProfileVO profileVO = (AgentProfileVO) ReflectionTestUtils.invokeMethod(
                new AgentProfileServiceImpl(null, null), "toVO", profile);
        assertEquals(12L, profileVO.getId());
        assertEquals("您好 ${变量1.姓名}", profileVO.getTemplate());

        AgentSkillDO skill = new AgentSkillDO();
        skill.setId(13L);
        skill.setSkillType(SkillTypeEnum.FUNCTION);
        skill.setHookPoint(SkillHookPointEnum.INTERCEPT_USER_TEXT);
        AgentSkillVO skillVO = (AgentSkillVO) ReflectionTestUtils.invokeMethod(
                new AgentSkillServiceImpl(null, null, null, null), "toDetailVO", skill);
        assertEquals(13L, skillVO.getId());
        assertEquals(SkillTypeEnum.FUNCTION, skillVO.getSkillType());
        assertEquals(SkillHookPointEnum.INTERCEPT_USER_TEXT, skillVO.getHookPoint());

        VariableDO variable = new VariableDO();
        variable.setId(14L);
        variable.setUrl("https://api.example.com/user");
        variable.setVariableInfo(List.of(new VariableInfoDTO()));
        VariableVO variableVO = (VariableVO) ReflectionTestUtils.invokeMethod(
                new VariableServiceImpl(null, null, null), "toVO", variable);
        assertEquals(14L, variableVO.getId());
        assertEquals("https://api.example.com/user", variableVO.getUrl());
        assertEquals(1, variableVO.getVariableInfo().size());

        for (Class<?> type : List.of(AgentKnowledgeVO.class, AgentProfileVO.class, AgentSkillVO.class, VariableVO.class)) {
            try {
                type.getDeclaredField("tenantCode");
                assertFalse(true, type.getSimpleName() + " 上不该存在 tenantCode 字段");
            } catch (NoSuchFieldException expected) {
                // 预期：字段不存在
            }
        }
    }

    /**
     * 智能体详情的子对象不得再内嵌实体：{@code skills} / {@code knowledges} 的元素类型必须是纯 POJO VO。
     *
     * <p>背景：{@code AgentDetailVO} 改为纯 POJO 后，原先直接塞 {@code AgentSkillDO} /
     * {@code AgentKnowledgeDO}（均继承 {@code TenantEntity}）会绕过「出参不继承实体」的守卫，
     * 把基类内部字段二次带进响应。</p>
     */
    @Test
    void agentDetailEmbedsVoNotEntity() throws Exception {
        assertEquals(AgentSkillVO.class, nestedElementType("skills"));
        assertEquals(AgentKnowledgeVO.class, nestedElementType("knowledges"));

        // 端到端：详情整体序列化后，除显式字典容器 params 外不得出现任何基类内部字段
        AgentDetailVO detail = new AgentDetailVO();
        detail.setId(21L);
        AgentSkillVO skill = new AgentSkillVO();
        skill.setId(22L);
        skill.setSkillName("查订单");
        AgentKnowledgeVO knowledge = new AgentKnowledgeVO();
        knowledge.setId(23L);
        knowledge.setName("退款政策");
        detail.setSkills(List.of(skill));
        detail.setKnowledges(List.of(knowledge));

        String body = json.writeValueAsString(detail);
        for (String field : INTERNAL_FIELDS) {
            if ("params".equals(field)) {
                continue;
            }
            assertFalse(body.contains("\"" + field + "\""),
                    "智能体详情不应包含基类内部字段 " + field + "，实际：" + body);
        }
    }

    /** 取 List 字段泛型元素类型；不是参数化类型直接判失败。 */
    private Class<?> nestedElementType(String fieldName) throws NoSuchFieldException {
        Type type = AgentDetailVO.class.getDeclaredField(fieldName).getGenericType();
        assertTrue(type instanceof ParameterizedType,
                fieldName + " 应为参数化类型，实际：" + type.getTypeName());
        return (Class<?>) ((ParameterizedType) type).getActualTypeArguments()[0];
    }

    private Set<String> keys(String body) throws Exception {
        return new java.util.HashSet<>(new ArrayList<>(json.readTree(body).propertyNames()));
    }
}
