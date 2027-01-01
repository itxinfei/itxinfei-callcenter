package com.itxinfei.callcenter.aster.tripartite.volcengine.realtime;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.itxinfei.callcenter.aster.realtime.model.RealtimeSessionConfig;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 火山 Seeduplex 协议报文自检
 *
 * <p>
 * 没有 Key 时无法真机联调，这里用反射直接检查 session.create 报文结构、
 * 工具定义摊平、音色/模型兜底以及 8k→16k 升采样，避免“只有编译通过”的空验证。
 * </p>
 *
 * @author itxinfei（心飞为你飞）
 */
class VolcRealtimeProtocolTest {

    private final ObjectMapper mapper = JsonMapper.builder().build();

    private RealtimeSessionConfig sampleConfig() {
        Map<String, Object> function = new LinkedHashMap<>();
        function.put("name", "queryOrder");
        function.put("description", "按订单号查询物流");
        Map<String, Object> parameters = new LinkedHashMap<>();
        parameters.put("type", "object");
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("orderNo", Map.of("type", "string"));
        parameters.put("properties", props);
        function.put("parameters", parameters);

        Map<String, Object> tool = new LinkedHashMap<>();
        tool.put("type", "function");
        tool.put("function", function);
        List<Map<String, Object>> tools = new ArrayList<>();
        tools.add(tool);

        Map<String, Object> params = new HashMap<>();
        params.put("speed", 10);

        return new RealtimeSessionConfig()
                // 故意填百炼模型名，验证会回落到火山固定版本号
                .setModel("qwen3.8-omni-flash-realtime")
                // 故意填百炼音色，验证会回落默认火山音色
                .setVoice("longanqian")
                .setInstructions("你是呼叫中心客服")
                .setModelParams(params)
                .setTools(tools);
    }

    @Test
    void sessionCreateMatchesSeeduplexContract() throws Exception {
        VolcRealtimeSession session = new VolcRealtimeSession(sampleConfig(), null);
        JsonNode root = invokeJson(session, "sessionCreate");

        assertEquals("session.create", root.path("type").asText());

        JsonNode s = root.path("session");
        assertEquals("1.2.6.1", s.path("model").asText(), "模型名必须是火山固定版本号");
        assertEquals("你是呼叫中心客服", s.path("instructions").asText());

        JsonNode in = s.path("audio").path("input").path("format");
        assertEquals("pcm", in.path("type").asText());
        assertEquals(16000, in.path("rate").asInt());

        JsonNode out = s.path("audio").path("output");
        assertEquals("pcm_s16le", out.path("format").path("type").asText());
        assertEquals(24000, out.path("format").path("rate").asInt());
        assertEquals("zh_female_vv_jupiter_bigtts", out.path("voice").asText(),
                "百炼音色必须回落默认火山音色");
        assertEquals(10, out.path("speed").asInt());

        JsonNode extension = root.path("extension");
        assertTrue(extension.has("asr") && extension.has("tts") && extension.has("dialog"));

        JsonNode tools = s.path("tools");
        assertEquals(1, tools.size());
        JsonNode tool = tools.get(0);
        assertEquals("function", tool.path("type").asText());
        assertEquals("queryOrder", tool.path("name").asText());
        assertEquals("按订单号查询物流", tool.path("description").asText());
        assertEquals("object", tool.path("parameters").path("type").asText());
        assertFalse(tool.has("function"), "火山要求扁平结构，不能带 function 包装");
    }

    @Test
    void volcVoiceWinsOverBailianVoice() throws Exception {
        RealtimeSessionConfig config = sampleConfig();
        Map<String, Object> params = new HashMap<>();
        params.put("volcVoice", "zh_male_shaonian_bigtts");
        config.setModelParams(params);

        VolcRealtimeSession session = new VolcRealtimeSession(config, null);
        Method voiceId = VolcRealtimeSession.class.getDeclaredMethod("voiceId");
        voiceId.setAccessible(true);
        assertEquals("zh_male_shaonian_bigtts", voiceId.invoke(session));
    }

    @Test
    void upsampleDoublesSampleCountAndInterpolates() throws Exception {
        short[] origin = {100, 300, 500, 700};
        byte[] pcm = new byte[origin.length * 2];
        for (int i = 0; i < origin.length; i++) {
            pcm[i * 2] = (byte) (origin[i] & 0xFF);
            pcm[i * 2 + 1] = (byte) ((origin[i] >> 8) & 0xFF);
        }

        Method upsample = VolcRealtimeSession.class.getDeclaredMethod("upsample2x", byte[].class);
        upsample.setAccessible(true);
        byte[] result = (byte[]) upsample.invoke(null, (Object) pcm);

        assertEquals(origin.length * 4, result.length);
        assertEquals(100, readSample(result, 0));
        assertEquals(200, readSample(result, 1), "相邻样本的中间值");
        assertEquals(300, readSample(result, 2));
        assertEquals(400, readSample(result, 3));
        // 末样本复制自身，避免尾部衰减
        assertEquals(700, readSample(result, 6));
        assertEquals(700, readSample(result, 7));
    }

    private JsonNode invokeJson(VolcRealtimeSession session, String method) throws Exception {
        Method target = VolcRealtimeSession.class.getDeclaredMethod(method);
        target.setAccessible(true);
        Object event = target.invoke(session);
        assertNotNull(event);
        return mapper.readTree(event.toString());
    }

    private static short readSample(byte[] pcm, int index) {
        int off = index * 2;
        return (short) ((pcm[off] & 0xFF) | (pcm[off + 1] << 8));
    }
}
