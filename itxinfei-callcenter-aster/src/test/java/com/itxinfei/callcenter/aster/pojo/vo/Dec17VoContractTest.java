package com.itxinfei.callcenter.aster.pojo.vo;

import com.itxinfei.callcenter.aster.dbs.entity.model.ModelDO;
import com.itxinfei.callcenter.aster.dbs.entity.webhook.WebhookDO;
import com.itxinfei.callcenter.aster.pojo.vo.model.ModelDetailVO;
import com.itxinfei.callcenter.aster.pojo.vo.webhook.WebhookVO;
import com.itxinfei.callcenter.aster.service.impl.CallModelServiceImpl;
import com.itxinfei.callcenter.aster.service.impl.WebhookServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * DEC-17 出参契约：{@code aster} 裸返 DO 的接口改造后，VO 序列化结果不得再带基类内部字段，
 * 写侧-only 的凭据（模型 Key、订阅签名密钥）不得出现在响应里。
 *
 * <p>这里钉住的是「防线本身」：谁往 VO 上加回 {@code tenantCode}/{@code createOrg}/
 * {@code params} 之类的基类字段，或者把 {@code secret} 从写侧-only 改成可读，本测试立刻变红。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
class Dec17VoContractTest {

    /**
     * 基类 TenantEntity 上属于「内部口径」的字段，一律不得出现在对外出参里。
     * <p>注意 {@code createUser} 不在此列：模型详情页与列表口径一致要展示创建人，属有意保留。</p>
     */
    private static final String[] INTERNAL_FIELDS = {
            "tenantCode", "createOrg", "updateUser", "updateTime", "deleteTime", "params"
    };

    /** 模型详情出参的白名单字段，多一个少一个都算契约被改 */
    private static final String[] MODEL_DETAIL_KEYS = {
            "id", "name", "provider", "protocol", "type", "model", "url", "apiKey",
            "maxCallSeconds", "maxDailySeconds", "promptPricePer1k", "completionPricePer1k",
            "createUser", "createTime"
    };

    private final ObjectMapper json = new ObjectMapper();

    @Test
    void modelDetailVONeverLeaksTenantInternals() throws Exception {
        ModelDetailVO vo = new ModelDetailVO();
        vo.setId(1L);
        vo.setName("qwen");
        vo.setProvider("dashscope");
        vo.setProtocol("openai-chat");
        vo.setType("4");
        vo.setModel("qwen-max");
        vo.setUrl("https://example.com/v1");
        vo.setApiKey("enc:v1:masked");
        vo.setCreateUser(9L);

        String body = json.writeValueAsString(vo);

        var node = json.readTree(body);
        List<String> actualKeys = new ArrayList<>(node.propertyNames());
        assertEquals(Set.of(MODEL_DETAIL_KEYS), Set.copyOf(actualKeys),
                "模型详情出参字段集必须与 VO 声明一致（多出的字段多为基类内部口径泄漏），实际：" + actualKeys);

        for (String field : INTERNAL_FIELDS) {
            assertFalse(body.contains("\"" + field + "\""),
                    "模型详情出参不应包含基类内部字段 " + field + "，实际响应：" + body);
        }
    }

    @Test
    void webhookVOSecretStaysWriteOnly() throws Exception {
        WebhookVO vo = new WebhookVO();
        vo.setId(1L);
        vo.setName("crm");
        vo.setUrl("https://crm.example.com/hook");
        vo.setSecret("sk-test-placeholder-secret");

        String body = json.writeValueAsString(vo);

        assertFalse(body.contains("sk-test-placeholder-secret"),
                "订阅签名密钥不得出现在响应里，实际响应：" + body);
        assertFalse(body.contains("\"secret\""), "secret 应为写侧-only 字段，实际响应：" + body);
    }

    /** 详情转换：Key 落掩码、type 与列表口径一致（字符串），页面字段不丢 */
    @Test
    void modelDetailMappingMasksKeyAndAlignsTypeWithList() {
        CallModelServiceImpl service = new CallModelServiceImpl(null, null, null);
        ModelDO model = new ModelDO()
                .setApiKey("sk-live-abcdef")
                .setType(4)
                .setName("qwen")
                .setProvider("dashscope")
                .setModel("qwen-max");

        ModelDetailVO vo = (ModelDetailVO) ReflectionTestUtils.invokeMethod(service, "toDetailVO", model);

        assertEquals("4", vo.getType(), "详情与列表对同一字段的输出类型必须一致（列表 VO 输出字符串）");
        assertNotEquals("sk-live-abcdef", vo.getApiKey(), "详情不得回显明文 API Key");
        assertTrue(vo.getApiKey().contains("*") || vo.getApiKey().startsWith("enc:v1:")
                        || vo.getApiKey().isEmpty(),
                "API Key 应给掩码或空，实际：" + vo.getApiKey());
        assertEquals("qwen", vo.getName());
        assertEquals("qwen-max", vo.getModel());
    }

    /** 订阅转换：secret 值本身可以带进 VO（供内部使用），但不得丢失，且其余字段完整 */
    @Test
    void webhookMappingKeepsBusinessFields() {
        WebhookServiceImpl service = new WebhookServiceImpl(null, null, null);
        WebhookDO entity = new WebhookDO()
                .setName("crm")
                .setUrl("https://crm.example.com/hook")
                .setSecret("sk-test-placeholder-internal")
                .setEvents("call.hangup")
                .setEnabled(1);

        var vo = (com.itxinfei.callcenter.aster.pojo.vo.webhook.WebhookVO)
                ReflectionTestUtils.invokeMethod(service, "toVO", entity);

        assertEquals("crm", vo.getName());
        assertEquals("https://crm.example.com/hook", vo.getUrl());
        assertEquals("call.hangup", vo.getEvents());
        assertEquals(1, vo.getEnabled());
        assertEquals("sk-test-placeholder-internal", vo.getSecret(), "secret 需保留给保存链路，只是不参与序列化");
    }
}
