package com.itxinfei.callcenter.aster.handler.nodes;

import cn.hutool.extra.spring.SpringUtil;
import com.alibaba.fastjson.JSONObject;
import com.itxinfei.callcenter.aster.ai.client.ChatClients;
import com.itxinfei.callcenter.aster.ai.enums.ChatModelType;
import com.itxinfei.callcenter.aster.constants.CallMessageTypeEnum;
import com.itxinfei.callcenter.aster.constants.TypeEnum;
import com.itxinfei.callcenter.aster.handler.nodes.granter.*;
import com.itxinfei.callcenter.aster.internal.agi.fastagi.support.AgiHangupEventManager;
import com.itxinfei.callcenter.aster.internal.agi.fastagi.support.AgiSupport;
import com.itxinfei.callcenter.aster.internal.audio.AsrClient;
import com.itxinfei.callcenter.aster.internal.audio.TtsClient;
import com.itxinfei.callcenter.aster.internal.dto.AsrIdle;
import com.itxinfei.callcenter.aster.internal.dto.AsrNoInterrupt;
import com.itxinfei.callcenter.aster.internal.media.AudioSocketSessionManager;
import com.itxinfei.callcenter.aster.internal.properties.AsteriskMediaProperties;
import com.itxinfei.callcenter.aster.internal.properties.AsteriskProperties;
import com.itxinfei.callcenter.aster.internal.utils.AgiContext;
import com.itxinfei.callcenter.aster.pojo.UserIntent;
import com.itxinfei.callcenter.aster.service.IProcessService;
import com.itxinfei.callcenter.aster.service.support.ServiceEvalService;
import com.itxinfei.callcenter.aster.service.support.VoicePathResolver;
import com.itxinfei.callcenter.aster.tripartite.property.AliProperty;
import com.itxinfei.callcenter.maxkb.api.feign.AgentChatClient;
import com.itxinfei.callcenter.platform.deploy.property.CallcenterProperties;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.resource.api.dto.SmsRequestSingleDTO;
import com.itxinfei.callcenter.resource.api.feign.SmsClient;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.redisson.api.RedissonClient;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationContext;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.util.ReflectionTestUtils;
import org.asteriskjava.fastagi.AgiChannel;
import org.asteriskjava.fastagi.AgiRequest;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * IVR 16 种节点的引擎级执行验证（docs/64 T2）。
 * <p>
 * 只测 {@link NodeState#proceed} 调度下的真实动作与跳转，不依赖 dialplan/AGI 端口。
 * 外部系统（MaxKB、大模型、短信、HTTP service、转人工落库）全部用 Mockito mock 或本地假 HTTP 服务代替，
 * 非真实链路；结论中的“通过”仅指引擎调度动作与 nextId 语义。
 * <p>
 * 节点类型 key 来源已核实：{@code NodeGranterFactory.getGranter(TypeEnum)} 用 {@code TypeEnum.toValue()}，
 * 而 {@code TypeEnum} 各常量直接引用对应 Granter 的 {@code GRANT_TYPE}，与 JsonSubTypes 的 name 一致。
 *
 * @author 心飞
 */
class IvrNodeExecutionTest {

    private static final String PHONE = "13800000000";
    private static ApplicationContext previousContext;

    private Fx fx;

    // ------------------------------------------------------------------
    // 最小 Spring 静态上下文：AgiSupport 字段初始化用 hutool SpringUtil 取 Bean，
    // RecordUtil 静态块用平台 SpringUtil 取 Bean。没有它们构造 AgiSupport 会 NPE。
    // ------------------------------------------------------------------
    @BeforeAll
    static void stubSpringContext() {
        previousContext = SpringUtil.getApplicationContext();

        GenericApplicationContext ctx = new GenericApplicationContext();
        ctx.registerBean(AgiHangupEventManager.class, () -> mock(AgiHangupEventManager.class));
        ctx.registerBean(AsteriskProperties.class, () -> mock(AsteriskProperties.class));
        ctx.registerBean(AudioSocketSessionManager.class, () -> mock(AudioSocketSessionManager.class));

        AsteriskMediaProperties mediaProperties = new AsteriskMediaProperties();
        mediaProperties.getStream().setHost("127.0.0.1");
        mediaProperties.getStream().setPort(18091);
        ctx.registerBean(AsteriskMediaProperties.class, () -> mediaProperties);

        CallcenterProperties callcenterProperties = new CallcenterProperties();
        callcenterProperties.setPort(18099);
        callcenterProperties.setServer(CallcenterProperties.Server.BOOT);
        ctx.registerBean(CallcenterProperties.class, () -> callcenterProperties);

        ctx.registerBean(RedissonClient.class, () -> mock(RedissonClient.class));

        ctx.refresh();
        new SpringUtil().setApplicationContext(ctx);
    }

    @AfterAll
    static void restoreSpringContext() {
        new SpringUtil().setApplicationContext(previousContext);
    }

    @AfterEach
    void tearDown() {
        if (fx != null) {
            AgiContext.clear(fx.channel);
            fx.shutdown();
        }
    }

    // ==================================================================
    // 节点类型注册 / 空流程 / 缺 start
    // ==================================================================

    @Test
    void typeEnumKeysMatchGranterGrantTypes() {
        Fx f = newFx();
        assertEquals(AnswerGranter.GRANT_TYPE, TypeEnum.ANSWER.toValue());
        assertEquals(ConditionGranter.GRANT_TYPE, TypeEnum.CONDITION.toValue());
        assertEquals(ServiceGranter.GRANT_TYPE, TypeEnum.SERVICE.toValue());
        assertEquals(ReceivedGranter.GRANT_TYPE, TypeEnum.RECEIVED.toValue());
        assertEquals(ScriptGranter.GRANT_TYPE, TypeEnum.SCRIPT.toValue());
        assertEquals(TransferGranter.GRANT_TYPE, TypeEnum.TRANSFER.toValue());
        assertEquals(MaxKBGranter.GRANT_TYPE, TypeEnum.MAXKB.toValue());
        assertEquals(GlobeValueGranter.GRANT_TYPE, TypeEnum.GLOBE_VALUE.toValue());
        assertEquals(SayGranter.GRANT_TYPE, TypeEnum.SAY.toValue());
        assertEquals(SentimentGranter.GRANT_TYPE, TypeEnum.SENTIMENT.toValue());
        assertEquals(HangupGranter.GRANT_TYPE, TypeEnum.HANGUP.toValue());
        assertEquals(ChildGranter.GRANT_TYPE, TypeEnum.CHILD.toValue());
        assertEquals(IntentionGranter.GRANT_TYPE, TypeEnum.INTENTION.toValue());
        assertEquals(ExtractGranter.GRANT_TYPE, TypeEnum.EXTRACT.toValue());
        assertEquals(SmsGranter.GRANT_TYPE, TypeEnum.SMS.toValue());

        for (TypeEnum type : TypeEnum.values()) {
            if (type == TypeEnum.START) {
                // start 无执行器，由 NodeState 直接作为入口定位下一节点
                assertNull(f.factory.getGranter(type), "start 不应有 granter");
                continue;
            }
            assertNotNull(f.factory.getGranter(type), "缺少 granter: " + type.toValue());
        }
    }

    @Test
    void emptyNodes_shouldEndWithoutError() {
        Fx f = newFx();
        Object result = new NodeState(List.of(), f.factory).proceed(f.support);
        assertNull(result);
        assertTrue(f.actions.isEmpty());
    }

    @Test
    void missingStart_shouldEndWithoutError() {
        Fx f = newFx();
        UserIntent.Node.SayNode n1 = say("n1", "'孤立节点'", "'X'");
        Object result = new NodeState(List.of(n1), f.factory).proceed(f.support);
        assertNull(result);
        assertTrue(f.actions.isEmpty());
    }

    @Test
    void startNextMissing_shouldEndWithoutError() {
        Fx f = newFx();
        UserIntent.Node.StartNode s = start("not-exist");
        Object result = new NodeState(List.of(s), f.factory).proceed(f.support);
        assertNull(result);
    }

    // ==================================================================
    // answer / received / say / script / variable-assign
    // ==================================================================

    @Test
    void answer_shouldCallRadioAndJumpToNext() {
        Fx f = newFx();
        f.support.radioResult("你好，请讲");

        UserIntent.Node.AnswerNode n1 = new UserIntent.Node.AnswerNode();
        n1.setCode("ans");
        n1.setName("询问");
        n1.setType(TypeEnum.ANSWER);
        n1.setJqrask("'请说话'");
        n1.setSilencePrompt(false);
        n1.setNextNode("probe");

        Object result = run(f, start("ans"), n1, probe("probe", "ans"));
        assertEquals("PROBE:你好，请讲", result);
        assertEquals(1, f.actions.stream().filter(a -> a.equals("radio:请说话")).count());
        assertTrue(f.actions.contains("playback:probe"));
    }

    @Test
    void received_shouldReturnDigitsAndJump() {
        Fx f = newFx();
        f.support.receivedResult("123");

        UserIntent.Node.ReceivedNode n1 = new UserIntent.Node.ReceivedNode();
        n1.setCode("recv");
        n1.setName("收号");
        n1.setType(TypeEnum.RECEIVED);
        n1.setJqrask("'请按键'");
        n1.setEnd("#");
        n1.setNextNode("probe");

        Object result = run(f, start("recv"), n1, probe("probe", "recv"));
        assertEquals("PROBE:123", result);
        assertTrue(f.actions.contains("received:请按键:#"));
    }

    @Test
    void say_shouldPlaybackResolvedPathAndJump() {
        Fx f = newFx();

        UserIntent.Node.SayNode n1 = say("say1", "'您好'", "'say-result'");
        n1.setNextNode("probe");

        Object result = run(f, start("say1"), n1, probe("probe", "say1"));
        assertEquals("PROBE:say-result", result);
        assertTrue(f.actions.contains("playback:您好"));
    }

    @Test
    void script_shouldEvalAndJump() {
        Fx f = newFx();

        UserIntent.Node.ScriptNode n1 = new UserIntent.Node.ScriptNode();
        n1.setCode("scr");
        n1.setName("脚本");
        n1.setType(TypeEnum.SCRIPT);
        n1.setScriptType("JS");
        n1.setScript("1 + 1");
        n1.setNextNode("probe");

        Object result = run(f, start("scr"), n1, probe("probe", "scr"));
        assertEquals("PROBE:2", result);
    }

    @Test
    void scriptSyntaxError_shouldNotLoseFlow() {
        Fx f = newFx();

        UserIntent.Node.ScriptNode n1 = new UserIntent.Node.ScriptNode();
        n1.setCode("scrBad");
        n1.setName("坏脚本");
        n1.setType(TypeEnum.SCRIPT);
        n1.setScriptType("JS");
        n1.setScript("(1 +");
        n1.setNextNode("probe");

        Object result = run(f, start("scrBad"), n1, probe("probe", "scrBad"));
        assertEquals("PROBE:脚本执行异常", result);
    }

    @Test
    void globeValue_shouldWriteVariableAndJump() {
        Fx f = newFx();

        UserIntent.Node.GlobeValueNode n1 = new UserIntent.Node.GlobeValueNode();
        n1.setCode("gv");
        n1.setName("全局变量");
        n1.setType(TypeEnum.GLOBE_VALUE);
        n1.setVariables(List.of(UserIntent.Node.GlobeValueNode.Variable.builder()
                .key("greeting").val("'你好'").build()));
        n1.setResult("'GV-OK'");
        n1.setNextNode("probe");

        Object result = run(f, start("gv"), n1, probe("probe", "gv"));
        assertEquals("PROBE:GV-OK", result);
        assertEquals("你好", AgiContext.<Object>cache(f.channel).get("greeting"));
        assertTrue(f.actions.stream().allMatch(a -> a.equals("playback:probe")));
    }

    // ==================================================================
    // condition（分支）
    // ==================================================================

    @Test
    void condition_shouldTakeFirstMatchedBranch() {
        Fx f = newFx();

        UserIntent.Node.ConditionNode n1 = condition("cond",
                condition(0, "1+1 == 2", "'C0'", "probe"),
                condition(1, "else", "'C1'", "probe"));

        Object result = run(f, start("cond"), n1, probe("probe", "cond"));
        assertEquals("PROBE:C0", result);
    }

    @Test
    void condition_shouldTakeSecondBranchWhenFirstFalse() {
        Fx f = newFx();

        UserIntent.Node.ConditionNode n1 = condition("cond",
                condition(0, "1+1 == 3", "'C0'", "probe"),
                condition(1, "1+1 == 2", "'C1'", "probe"));

        Object result = run(f, start("cond"), n1, probe("probe", "cond"));
        assertEquals("PROBE:C1", result);
    }

    // ==================================================================
    // maxKB / service / transfer / hangup
    // ==================================================================

    @Test
    void maxKB_shouldReturnAgentAnswerAndJump() {
        Fx f = newFx();
        when(f.agentChatClient.message(PHONE, "agent-1", "订单问题", false)).thenReturn(R.data("答案"));

        UserIntent.Node.MaxKBNode n1 = new UserIntent.Node.MaxKBNode();
        n1.setCode("kb");
        n1.setName("智能体");
        n1.setType(TypeEnum.MAXKB);
        // MaxKB 节点 issue 不做 SpEL 解析，按字面量模板替换，故此处用不带引号的原文
        n1.setIssue("订单问题");
        n1.setAgent("agent-1");
        n1.setReChat(false);
        n1.setFailResult("兜底");
        n1.setNextNode("probe");

        Object result = run(f, start("kb"), n1, probe("probe", "kb"));
        assertEquals("PROBE:答案", result);
        verify(f.agentChatClient).message(PHONE, "agent-1", "订单问题", false);
    }

    @Test
    void maxKBFailure_shouldReturnFailResultAndContinue() {
        Fx f = newFx();
        when(f.agentChatClient.message(anyString(), anyString(), anyString(), anyBoolean()))
                .thenReturn(R.fail("boom"));

        UserIntent.Node.MaxKBNode n1 = new UserIntent.Node.MaxKBNode();
        n1.setCode("kb2");
        n1.setName("智能体");
        n1.setType(TypeEnum.MAXKB);
        n1.setIssue("'问题'");
        n1.setAgent("agent-1");
        n1.setFailResult("兜底文案");
        n1.setNextNode("probe");

        Object result = run(f, start("kb2"), n1, probe("probe", "kb2"));
        assertEquals("PROBE:兜底文案", result);
    }

    @Test
    void service_shouldPostAndExtractResultAndJump() throws IOException {
        Fx f = newFx();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/svc", exchange -> {
            try {
                exchange.getRequestBody().readAllBytes();
                byte[] resp = "{\"reply\":\"hello\"}".getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, resp.length);
                exchange.getResponseBody().write(resp);
            } catch (IOException e) {
                throw new RuntimeException(e);
            } finally {
                exchange.close();
            }
        });
        server.start();
        try {
            int port = server.getAddress().getPort();
            UserIntent.Node.ServiceNode n1 = new UserIntent.Node.ServiceNode();
            n1.setCode("svc");
            n1.setName("接口");
            n1.setType(TypeEnum.SERVICE);
            n1.setMethod("POST");
            n1.setUrl("http://127.0.0.1:" + port + "/svc");
            n1.setBody(new tools.jackson.databind.ObjectMapper().readTree("{\"k\":\"${x}\"}"));
            n1.setResult("reply");
            n1.setPlayWait("等待音");
            n1.setNextNode("probe");

            Object result = run(f, start("svc"), n1, probe("probe", "svc"));
            assertEquals("PROBE:hello", result);
            assertTrue(f.actions.contains("playback:等待音"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void serviceException_shouldNotThrowAndShouldSkipConfiguredNextNode() {
        Fx f = newFx();

        UserIntent.Node.ServiceNode n1 = new UserIntent.Node.ServiceNode();
        n1.setCode("svcBad");
        n1.setName("坏接口");
        n1.setType(TypeEnum.SERVICE);
        n1.setMethod("GET");
        n1.setUrl("http://127.0.0.1:1/nope");
        n1.setResult("reply");
        n1.setNextNode("fallback");

        Object result = run(f, start("svcBad"), n1, say("fallback", "'FB'", "'FB-DONE'"));
        // 代码事实：异常分支固定 nextId="end"，配置的下跳被丢弃（见报告 D-T2-02）
        assertNull(result);
        assertFalse(f.actions.contains("playback:FB"));
    }

    @Test
    void transferThrough_shouldRecordAndJumpThrough() {
        Fx f = newFx();

        UserIntent.Node.TransferNode n1 = transfer("tr",
                through("'ok'", "probe"), unThrough("'fail'", "probe"));

        Object result = run(f, start("tr"), n1, probe("probe", "tr"));
        assertEquals("PROBE:ok", result);

        assertTrue(f.actions.contains("playback:接通语"));
        // RecordingAgiSupport 记录的 exec 动作格式为 exec:<application>:<options 逗号连接>
        assertEquals(1, f.actions.stream().filter(a -> a.startsWith("exec:queue:q1,")).count());
        assertTrue(f.actions.stream().anyMatch(a -> a.equals("exec:queue:q1,cn,,,10")));
        assertTrue(f.actions.stream().anyMatch(a -> a.startsWith("setVariable:")));
        assertTrue(f.actions.stream().anyMatch(a -> a.startsWith("stopMixMonitor:")));

        verify(f.processService).saveMessage(eq(f.uniqueId), eq("转接人工：成功"),
                anyString(), eq(CallMessageTypeEnum.TRANSFER));
        verify(f.serviceEvalService).evaluate(same(f.support), eq("q1"));
    }

    @Test
    void transferUnThrough_shouldJumpUnThrough() {
        Fx f = newFx();
        f.variables.put("ABANDONED", "TRUE");

        UserIntent.Node.TransferNode n1 = transfer("tr2",
                through("'ok'", "probe"), unThrough("'fail'", "probe"));

        Object result = run(f, start("tr2"), n1, probe("probe", "tr2"));
        assertEquals("PROBE:fail", result);
        verify(f.processService).saveMessage(eq(f.uniqueId), eq("转接人工：失败"),
                isNull(String.class), eq(CallMessageTypeEnum.TRANSFER));
        verify(f.serviceEvalService, never()).evaluate(any(), anyString());
    }

    @Test
    void hangup_shouldPlaybackThenHangupAndStop() {
        Fx f = newFx();

        UserIntent.Node.HangupNode n1 = new UserIntent.Node.HangupNode();
        n1.setCode("hp");
        n1.setName("挂机");
        n1.setType(TypeEnum.HANGUP);
        n1.setMessage("再见");
        n1.setNextNode("end");

        Object result = run(f, start("hp"), n1);
        assertNull(result);
        assertEquals(List.of("playback:再见", "hangup"), f.actions);
    }

    @Test
    void hangupWithRealNextNode_shouldKeepScheduling_defect() {
        Fx f = newFx();

        UserIntent.Node.HangupNode n1 = new UserIntent.Node.HangupNode();
        n1.setCode("hp2");
        n1.setName("挂机");
        n1.setType(TypeEnum.HANGUP);
        n1.setMessage("'再见'");
        n1.setNextNode("after");

        Object result = run(f, start("hp2"), n1, say("after", "'AFTER'", "'AFTER-DONE'"));
        // 代码事实：hangup 后 NodeState 未停止调度，继续执行了 after 节点（见报告 D-T2-01）
        assertEquals("AFTER-DONE", result);
        assertTrue(f.actions.indexOf("hangup") < f.actions.indexOf("playback:AFTER"));
    }

    // ==================================================================
    // sentiment / intention / extract / sms / child
    // ==================================================================

    @Test
    void sentimentFront_shouldJumpFront() {
        Fx f = newFx();
        chatClientReturningEntity(new SentimentGranter.Sentiment("front", 1.0));

        UserIntent.Node.SentimentNode n1 = sentiment("sen", "deepseek", "'态度好'",
                front("'F'", "probe"), negative("'N'", "probe"), neuter("'U'", "probe"));

        Object result = run(f, start("sen"), n1, probe("probe", "sen"));
        assertEquals("PROBE:F", result);
    }

    @Test
    void sentimentFallbackNeuter_shouldJumpNeuter() {
        Fx f = newFx();
        // provider 返回 null：未配置大模型时降级中性
        when(f.chatClientsProvider.getIfAvailable()).thenReturn(null);

        UserIntent.Node.SentimentNode n1 = sentiment("sen2", "deepseek", "'嗯'",
                front("'F'", "probe"), negative("'N'", "probe"), neuter("'U'", "probe"));

        Object result = run(f, start("sen2"), n1, probe("probe", "sen2"));
        assertEquals("PROBE:U", result);
    }

    @Test
    void intentionQuickMatch_shouldJumpWithoutCallingModel() {
        Fx f = newFx();

        UserIntent.Node.IntentionNode n1 = intention("int", "'我要咨询'",
                intent("c1", "咨询", "咨询", "probe"),
                intent("c2", "投诉", "投诉", "probe"),
                intent("other", "其他", "其他", "probe"));

        Object result = run(f, start("int"), n1, probe("probe", "int"));
        assertEquals("PROBE:c1", result);
        verify(f.chatClientsProvider, never()).getIfAvailable();
    }

    @Test
    void intentionNoModel_shouldFallToOther() {
        Fx f = newFx();
        when(f.chatClientsProvider.getIfAvailable()).thenReturn(null);

        UserIntent.Node.IntentionNode n1 = intention("int2", "'随便说说'",
                intent("c1", "咨询", "咨询", "probe"),
                intent("other", "其他", "其他", "probe"));

        Object result = run(f, start("int2"), n1, probe("probe", "int2"));
        assertEquals("PROBE:other", result);
        verify(f.chatClientsProvider).getIfAvailable();
    }

    @Test
    void intentionModel_shouldFollowReturnedIntent() {
        Fx f = newFx();
        chatClientReturningEntity(new IntentionGranter.Intention("c2", 0.9));

        UserIntent.Node.IntentionNode n1 = intention("int3", "'我想投诉'",
                intent("c1", "咨询", "咨询", "probe"),
                intent("c2", "投诉", "投诉", "probe"),
                intent("other", "其他", "其他", "probe"));

        Object result = run(f, start("int3"), n1, probe("probe", "int3"));
        assertEquals("PROBE:c2", result);
    }

    @Test
    void extractSync_shouldReturnJsonAndJump() {
        Fx f = newFx();
        chatClientReturningContent("{\"order\":\"A123\"}");

        UserIntent.Node.ExtractNode n1 = new UserIntent.Node.ExtractNode();
        n1.setCode("ext");
        n1.setName("提取");
        n1.setType(TypeEnum.EXTRACT);
        n1.setText("'我的订单号是 A123'");
        n1.setKeys(Map.of("order", "订单号"));
        n1.setAsync(false);
        n1.setNextNode("probe");

        Object result = run(f, start("ext"), n1, probe("probe", "ext"));
        assertEquals("PROBE:{\"order\":\"A123\"}", result);
    }

    @Test
    void extractBlankText_shouldReturnEmptyJson() {
        Fx f = newFx();

        UserIntent.Node.ExtractNode n1 = new UserIntent.Node.ExtractNode();
        n1.setCode("ext2");
        n1.setName("空文本");
        n1.setType(TypeEnum.EXTRACT);
        n1.setText("''");
        n1.setKeys(Map.of("order", "订单号"));
        n1.setAsync(true);
        n1.setNextNode("end");

        Object result = run(f, start("ext2"), n1);
        assertInstanceOf(JSONObject.class, result);
        assertTrue(((JSONObject) result).isEmpty());
    }

    @Test
    void sms_shouldSendAsyncAndJump() {
        Fx f = newFx();
        when(f.smsClient.sendSingle(any())).thenReturn(R.data(true));

        UserIntent.Node.SmsNode n1 = new UserIntent.Node.SmsNode();
        n1.setCode("sms");
        n1.setName("短信");
        n1.setType(TypeEnum.SMS);
        n1.setSmsCode("SMS_1");
        n1.setPhone("'13800000000'");
        n1.setParams(Map.of("code", "'1234'"));
        n1.setNextNode("end");

        Object result = run(f, start("sms"), n1);
        assertInstanceOf(CompletableFuture.class, result);

        verify(f.smsClient, timeout(2000)).sendSingle(argThat((SmsRequestSingleDTO dto) ->
                "SMS_1".equals(dto.getCode())
                        && PHONE.equals(dto.getPhone())
                        && "1234".equals(dto.getMap().get("code"))));
    }

    @Test
    void child_shouldRunSubFlowAndReturnItsResult() {
        Fx f = newFx();

        UserIntent.Node.StartNode subStart = start("sub-say");
        UserIntent.Node.SayNode subSay = say("sub-say", "'子流程'", "'SUB'");
        doReturn(List.of(subStart, subSay)).when(f.processService).findCompleteFlow(7L);

        UserIntent.Node.ChildNodes n1 = new UserIntent.Node.ChildNodes();
        n1.setCode("child");
        n1.setName("子流程");
        n1.setType(TypeEnum.CHILD);
        n1.setIssue("'用户问题'");
        n1.setIntentId(7L);
        n1.setIntentCode("INT-1");
        n1.setIntentName("意图一");
        n1.setNextNode("probe");

        Object result = run(f, start("child"), n1, probe("probe", "child"));
        assertEquals("PROBE:SUB", result);
        assertTrue(f.actions.contains("playback:子流程"));
        verify(f.processService).findCompleteFlow(7L);
    }

    @Test
    void childEmptyFlow_shouldReturnNullAndStillJump() {
        Fx f = newFx();
        when(f.processService.findCompleteFlow(8L)).thenReturn(List.of());

        UserIntent.Node.ChildNodes n1 = new UserIntent.Node.ChildNodes();
        n1.setCode("child2");
        n1.setName("空子流程");
        n1.setType(TypeEnum.CHILD);
        n1.setIssue("'用户问题'");
        n1.setIntentId(8L);
        n1.setIntentCode("INT-2");
        n1.setIntentName("意图二");
        n1.setNextNode("after");

        // 子流程为空时 ChildGranter 返回 null，但仍按配置的 nextNode 继续调度
        Object result = run(f, start("child2"), n1, say("after", "'AFTER'", "'AFTER-DONE'"));
        assertEquals("AFTER-DONE", result);
        assertTrue(f.actions.contains("playback:AFTER"));
    }

    // ==================================================================
    // helpers
    // ==================================================================

    private Fx newFx() {
        fx = new Fx();
        return fx;
    }

    private Object run(Fx f, UserIntent.Node... nodes) {
        return new NodeState(new ArrayList<>(List.of(nodes)), f.factory).proceed(f.support);
    }

    private UserIntent.Node.StartNode start(String next) {
        UserIntent.Node.StartNode s = new UserIntent.Node.StartNode();
        s.setCode("start");
        s.setName("开始");
        s.setType(TypeEnum.START);
        s.setNextNode(next);
        return s;
    }

    private UserIntent.Node.SayNode say(String code, String play, String result) {
        UserIntent.Node.SayNode n = new UserIntent.Node.SayNode();
        n.setCode(code);
        n.setName(code);
        n.setType(TypeEnum.SAY);
        n.setPlay(play);
        n.setResult(result);
        n.setNextNode("end");
        return n;
    }

    /** 探针节点：读取上一节点刷入上下文的执行结果，用于同时证明「跳转发生」与「结果值」。 */
    private UserIntent.Node.SayNode probe(String code, String sourceCode) {
        UserIntent.Node.SayNode n = new UserIntent.Node.SayNode();
        n.setCode(code);
        n.setName("probe");
        n.setType(TypeEnum.SAY);
        n.setPlay("'probe'");
        n.setResult("'PROBE:' + #" + sourceCode);
        n.setNextNode("end");
        return n;
    }

    private UserIntent.Node.ConditionNode.Condition condition(int index, String cond, String result, String next) {
        UserIntent.Node.ConditionNode.Condition c = new UserIntent.Node.ConditionNode.Condition();
        c.setIndex(index);
        c.setCondition(cond);
        c.setResult(result);
        c.setNextNode(next);
        return c;
    }

    private UserIntent.Node.ConditionNode condition(String code, UserIntent.Node.ConditionNode.Condition... conds) {
        UserIntent.Node.ConditionNode n = new UserIntent.Node.ConditionNode();
        n.setCode(code);
        n.setName(code);
        n.setType(TypeEnum.CONDITION);
        n.setConditions(List.of(conds));
        return n;
    }

    private UserIntent.Node.TransferNode transfer(String code,
                                                  UserIntent.Node.TransferNode.Through through,
                                                  UserIntent.Node.TransferNode.UnThrough unThrough) {
        UserIntent.Node.TransferNode n = new UserIntent.Node.TransferNode();
        n.setCode(code);
        n.setName(code);
        n.setType(TypeEnum.TRANSFER);
        n.setQueueName("q1");
        n.setRingTime(10);
        n.setStartAnswer("接通语");
        n.setThrough(through);
        n.setUnThrough(unThrough);
        return n;
    }

    private UserIntent.Node.TransferNode.Through through(String result, String next) {
        UserIntent.Node.TransferNode.Through t = new UserIntent.Node.TransferNode.Through();
        t.setResult(result);
        t.setNextNode(next);
        return t;
    }

    private UserIntent.Node.TransferNode.UnThrough unThrough(String result, String next) {
        UserIntent.Node.TransferNode.UnThrough t = new UserIntent.Node.TransferNode.UnThrough();
        t.setResult(result);
        t.setNextNode(next);
        return t;
    }

    private UserIntent.Node.SentimentNode sentiment(String code, String model, String message,
                                                    UserIntent.Node.SentimentNode.Front front,
                                                    UserIntent.Node.SentimentNode.Negative negative,
                                                    UserIntent.Node.SentimentNode.Neuter neuter) {
        UserIntent.Node.SentimentNode n = new UserIntent.Node.SentimentNode();
        n.setCode(code);
        n.setName(code);
        n.setType(TypeEnum.SENTIMENT);
        n.setModel(model);
        n.setMessage(message);
        n.setFront(front);
        n.setNegative(negative);
        n.setNeuter(neuter);
        return n;
    }

    private UserIntent.Node.SentimentNode.Front front(String result, String next) {
        UserIntent.Node.SentimentNode.Front f = new UserIntent.Node.SentimentNode.Front();
        f.setResult(result);
        f.setNextNode(next);
        return f;
    }

    private UserIntent.Node.SentimentNode.Negative negative(String result, String next) {
        UserIntent.Node.SentimentNode.Negative f = new UserIntent.Node.SentimentNode.Negative();
        f.setResult(result);
        f.setNextNode(next);
        return f;
    }

    private UserIntent.Node.SentimentNode.Neuter neuter(String result, String next) {
        UserIntent.Node.SentimentNode.Neuter f = new UserIntent.Node.SentimentNode.Neuter();
        f.setResult(result);
        f.setNextNode(next);
        return f;
    }

    private UserIntent.Node.IntentionNode.Intention intent(String code, String description, String reg, String next) {
        return UserIntent.Node.IntentionNode.Intention.builder()
                .code(code)
                .description(description)
                .quickMatchReg(reg)
                .nextNode(next)
                .build();
    }

    private UserIntent.Node.IntentionNode intention(String code, String question,
                                                    UserIntent.Node.IntentionNode.Intention... intents) {
        UserIntent.Node.IntentionNode n = new UserIntent.Node.IntentionNode();
        n.setCode(code);
        n.setName(code);
        n.setType(TypeEnum.INTENTION);
        n.setQuestion(question);
        n.setIntents(List.of(intents));
        return n;
    }

    /**
     * 构造一个 mocked ChatClients：entity(Class) 返回给定值。
     * Spring AI 的流式链（prompt/options/system/user/call）全部用 Mockito mock 搭起来。
     */
    private void chatClientReturningEntity(Object value) {
        ChatClients clients = mock(ChatClients.class);
        ChatClient client = mock(ChatClient.class);
        ChatClient.ChatClientRequestSpec spec = mock(ChatClient.ChatClientRequestSpec.class);
        ChatClient.CallResponseSpec call = mock(ChatClient.CallResponseSpec.class);

        when(clients.client()).thenReturn(client);
        when(clients.client(any(ChatModelType.class))).thenReturn(client);
        when(client.prompt()).thenReturn(spec);
        when(spec.options(any(ChatOptions.Builder.class))).thenReturn(spec);
        when(spec.system(anyString())).thenReturn(spec);
        when(spec.user(ArgumentMatchers.<Consumer<ChatClient.PromptUserSpec>>any())).thenReturn(spec);
        when(spec.call()).thenReturn(call);
        when(call.entity(any(Class.class))).thenAnswer(inv -> value);

        when(fx.chatClientsProvider.getIfAvailable()).thenReturn(clients);
    }

    /** 同上，但 content() 返回给定字符串（extract 节点用）。 */
    private void chatClientReturningContent(String content) {
        ChatClients clients = mock(ChatClients.class);
        ChatClient client = mock(ChatClient.class);
        ChatClient.ChatClientRequestSpec spec = mock(ChatClient.ChatClientRequestSpec.class);
        ChatClient.CallResponseSpec call = mock(ChatClient.CallResponseSpec.class);

        when(clients.client()).thenReturn(client);
        when(client.prompt()).thenReturn(spec);
        when(spec.options(any(ChatOptions.Builder.class))).thenReturn(spec);
        when(spec.system(anyString())).thenReturn(spec);
        when(spec.user(ArgumentMatchers.<Consumer<ChatClient.PromptUserSpec>>any())).thenReturn(spec);
        when(spec.call()).thenReturn(call);
        when(call.content()).thenReturn(content);

        when(fx.chatClientsProvider.getIfAvailable()).thenReturn(clients);
    }

    // ==================================================================
    // 测试夹具
    // ==================================================================

    @SuppressWarnings({"rawtypes", "unchecked"})
    class Fx {
        final List<String> actions = new ArrayList<>();
        final Map<String, String> variables = new LinkedHashMap<>();

        final String uniqueId = UUID.randomUUID().toString();
        final AgiChannel channel = mock(AgiChannel.class);
        final AgiRequest request = mock(AgiRequest.class);
        final VoicePathResolver voicePathResolver = mock(VoicePathResolver.class);
        final IProcessService processService = mock(IProcessService.class);
        final ServiceEvalService serviceEvalService = mock(ServiceEvalService.class);
        final AgentChatClient agentChatClient = mock(AgentChatClient.class);
        final SmsClient smsClient = mock(SmsClient.class);
        final AliProperty aliProperty = mock(AliProperty.class);
        final ObjectProvider<ChatClients> chatClientsProvider = mock(ObjectProvider.class);
        final ThreadPoolTaskExecutor taskExecutor;
        final RecordingAgiSupport support;
        final NodeGranterFactory factory;

        Fx() {
            when(channel.getUniqueId()).thenReturn(uniqueId);
            when(voicePathResolver.resolve(anyString())).thenAnswer(inv -> inv.getArgument(0));

            support = new RecordingAgiSupport(channel, request, Thread.currentThread(), actions, variables);

            ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
            executor.setCorePoolSize(2);
            executor.setMaxPoolSize(2);
            executor.setQueueCapacity(20);
            executor.setThreadNamePrefix("ivr-test-");
            executor.initialize();
            taskExecutor = executor;

            AnswerGranter answer = new AnswerGranter();
            ConditionGranter condition = new ConditionGranter();
            ReceivedGranter received = new ReceivedGranter();
            ScriptGranter script = new ScriptGranter();
            SayGranter say = new SayGranter(voicePathResolver);
            GlobeValueGranter globeValue = new GlobeValueGranter();
            MaxKBGranter maxKB = new MaxKBGranter(agentChatClient);
            HangupGranter hangup = new HangupGranter(voicePathResolver);

            ServiceGranter service = new ServiceGranter(voicePathResolver);
            ReflectionTestUtils.setField(service, "connectTimeoutMs", 2000);
            ReflectionTestUtils.setField(service, "readTimeoutMs", 2000);

            TransferGranter transfer = new TransferGranter(processService, serviceEvalService, voicePathResolver);
            SentimentGranter sentiment = new SentimentGranter(aliProperty, chatClientsProvider);
            ExtractGranter extract = new ExtractGranter(taskExecutor, chatClientsProvider);
            SmsGranter sms = new SmsGranter(taskExecutor, smsClient);
            IntentionGranter intention = new IntentionGranter(chatClientsProvider);

            ChildGranter child = new ChildGranter();
            ReflectionTestUtils.setField(child, "processService", processService);

            Map pool = new LinkedHashMap();
            pool.put(TypeEnum.ANSWER.toValue(), answer);
            pool.put(TypeEnum.CONDITION.toValue(), condition);
            pool.put(TypeEnum.SERVICE.toValue(), service);
            pool.put(TypeEnum.RECEIVED.toValue(), received);
            pool.put(TypeEnum.SCRIPT.toValue(), script);
            pool.put(TypeEnum.TRANSFER.toValue(), transfer);
            pool.put(TypeEnum.MAXKB.toValue(), maxKB);
            pool.put(TypeEnum.GLOBE_VALUE.toValue(), globeValue);
            pool.put(TypeEnum.SAY.toValue(), say);
            pool.put(TypeEnum.SENTIMENT.toValue(), sentiment);
            pool.put(TypeEnum.HANGUP.toValue(), hangup);
            pool.put(TypeEnum.INTENTION.toValue(), intention);
            pool.put(TypeEnum.EXTRACT.toValue(), extract);
            pool.put(TypeEnum.SMS.toValue(), sms);
            pool.put(TypeEnum.CHILD.toValue(), child);

            factory = new NodeGranterFactory(pool);
            ReflectionTestUtils.setField(child, "nodeGranterFactory", factory);
        }

        void shutdown() {
            taskExecutor.shutdown();
        }
    }

    /**
     * 记录型假通道：把放音/收号/识别/命令等副作用写成有序动作列表，收号与识别返回预设值。
     */
    static class RecordingAgiSupport extends AgiSupport {
        private final List<String> actions;
        private final Map<String, String> variables;
        private String radioResult = "";
        private String receivedResult = "";

        RecordingAgiSupport(AgiChannel channel, AgiRequest request, Thread thread,
                            List<String> actions, Map<String, String> variables) {
            super(channel, request, thread);
            this.actions = actions;
            this.variables = variables;
        }

        RecordingAgiSupport radioResult(String value) {
            this.radioResult = value;
            return this;
        }

        RecordingAgiSupport receivedResult(String value) {
            this.receivedResult = value;
            return this;
        }

        @Override
        protected AsrClient initAsr() {
            return null;
        }

        @Override
        protected TtsClient initTts() {
            return null;
        }

        @Override
        public void realtimeData(Boolean isBot, byte[] pcm, String content) {
            // 空实现：本测试不校验实时媒体回调
        }

        @Override
        public String getPhone() {
            return PHONE;
        }

        @Override
        public void playback(String say) {
            actions.add("playback:" + say);
        }

        @Override
        public String received(String say, String end) {
            return received(say, end, -1);
        }

        @Override
        public String received(String say, String end, long timeout) {
            actions.add("received:" + say + ":" + end);
            return receivedResult;
        }

        @Override
        public String radio() {
            return radio(null, null, null);
        }

        @Override
        public String radio(String say) {
            return radio(say, null, null);
        }

        @Override
        public String radio(String say, AsrIdle asrIdle) {
            return radio(say, asrIdle, null);
        }

        @Override
        public String radio(String say, List<AsrNoInterrupt> asrNoInterrupts) {
            return radio(say, null, asrNoInterrupts);
        }

        @Override
        public synchronized String radio(String say, AsrIdle asrIdle, List<AsrNoInterrupt> asrNoInterrupts) {
            actions.add("radio:" + say);
            return radioResult;
        }

        @Override
        public int exec(String application) {
            actions.add("exec:" + application);
            return 0;
        }

        @Override
        public int exec(String application, String... options) {
            actions.add("exec:" + application + ":" + String.join(",", options));
            return 0;
        }

        @Override
        public void setVariable(String name, String value) {
            actions.add("setVariable:" + name + "=" + value);
            variables.put(name, value);
        }

        @Override
        public String getVariable(String name) {
            actions.add("getVariable:" + name);
            return variables.get(name);
        }

        @Override
        public void answer() {
            actions.add("answer");
        }

        @Override
        public void hangup() {
            actions.add("hangup");
        }

        @Override
        public void stopPlay() {
            actions.add("stopPlay");
        }

        @Override
        public String mixMonitor(String url) {
            actions.add("mixMonitor:" + url);
            return "rec-" + actions.size();
        }

        @Override
        public void stopMixMonitor(String recordId) {
            actions.add("stopMixMonitor:" + recordId);
        }
    }
}
