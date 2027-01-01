package com.itxinfei.callcenter.aster.service.impl;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.aster.dbs.dao.agent.CallAgentDao;
import com.itxinfei.callcenter.aster.dbs.dao.model.CallModelDao;
import com.itxinfei.callcenter.aster.dbs.dao.model.ModelVoiceDao;
import com.itxinfei.callcenter.aster.dbs.dao.model.mapper.ModelMapper;
import com.itxinfei.callcenter.aster.dbs.entity.agent.AgentDO;
import com.itxinfei.callcenter.aster.dbs.entity.model.ModelDO;
import com.itxinfei.callcenter.aster.dbs.entity.model.ModelVoiceDO;
import com.itxinfei.callcenter.aster.pojo.vo.SelectCodeVo;
import com.itxinfei.callcenter.aster.pojo.vo.model.CallModelListVO;
import com.itxinfei.callcenter.aster.pojo.vo.model.ModelDetailVO;
import com.itxinfei.callcenter.aster.pojo.vo.model.ModelProbeVO;
import com.itxinfei.callcenter.aster.pojo.vo.model.ModelQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.model.ModelVerifyVO;
import com.itxinfei.callcenter.aster.pojo.vo.model.ModelVerifyVO.CheckStep;
import com.itxinfei.callcenter.aster.pojo.vo.model.ModelVoiceQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.model.ModelVoiceVO;
import com.itxinfei.callcenter.aster.realtime.cascaded.OpenAiChatClient;
import com.itxinfei.callcenter.aster.realtime.openaichat.OpenAiChatAdapter;
import com.itxinfei.callcenter.aster.service.ICallModelService;
import com.itxinfei.callcenter.aster.support.crypto.SecretCipher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

/**
 * 模型配置 Service 实现
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CallModelServiceImpl extends BaseServiceImpl<ModelMapper, ModelDO> implements ICallModelService {

    private final CallModelDao callModelDao;
    private final CallAgentDao callAgentDao;
    private final ModelVoiceDao modelVoiceDao;

    /** 探测输出用的时间格式 */
    private static final DateTimeFormatter PROBE_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    /** 建连超时，探针是页面按钮触发的短操作，不能拖太久 */
    private static final int PROBE_CONNECT_TIMEOUT_MS = 3000;

    @Override
    public Pg<CallModelListVO> page(ModelQueryVO query) {
        return callModelDao.pageListVO(query);
    }

    @Override
    public ModelDetailVO detail(Long id) {
        CallcenterAssert.notNull(id, CallcenterError.Business, "模型ID不能为空");
        ModelDO model = getById(id);
        CallcenterAssert.notNull(model, CallcenterError.Business, "模型不存在");
        return toDetailVO(model);
    }

    /**
     * DO → 详情 VO：只带页面要用的字段，基类内部字段（tenantCode/createOrg/updateUser/
     * updateTime/params）一律不出网。{@code apiKey} 只给掩码，编辑时留空即表示不修改。
     */
    private ModelDetailVO toDetailVO(ModelDO model) {
        ModelDetailVO vo = new ModelDetailVO();
        vo.setId(model.getId());
        vo.setName(model.getName());
        vo.setProvider(model.getProvider());
        vo.setProtocol(model.getProtocol());
        // 列表 VO 的 type 是字符串（历史映射口径），详情保持一致，避免同一实体两处类型不同
        vo.setType(Fc.isNull(model.getType()) ? null : String.valueOf(model.getType()));
        vo.setModel(model.getModel());
        vo.setUrl(model.getUrl());
        vo.setApiKey(SecretCipher.mask(model.getApiKey()));
        vo.setMaxCallSeconds(model.getMaxCallSeconds());
        vo.setMaxDailySeconds(model.getMaxDailySeconds());
        vo.setPromptPricePer1k(model.getPromptPricePer1k());
        vo.setCompletionPricePer1k(model.getCompletionPricePer1k());
        vo.setCreateUser(model.getCreateUser());
        vo.setCreateTime(model.getCreateTime());
        return vo;
    }

    @Override
    public ModelProbeVO probe(Long id) {
        CallcenterAssert.notNull(id, CallcenterError.Business, "模型ID不能为空");
        ModelDO model = getById(id);
        CallcenterAssert.notNull(model, CallcenterError.Business, "模型不存在");

        ModelProbeVO vo = new ModelProbeVO();
        vo.setId(model.getId());
        vo.setName(model.getName());
        vo.setUrl(model.getUrl());
        vo.setCheckedAt(LocalDateTime.now().format(PROBE_TIME_FORMAT));
        vo.setDnsMillis(-1L);
        vo.setConnectMillis(-1L);

        URI uri;
        try {
            uri = URI.create(Fc.isBlank(model.getUrl()) ? "" : model.getUrl().trim());
        } catch (IllegalArgumentException e) {
            vo.setReachable(false);
            vo.setMessage("地址格式不合法：" + e.getMessage());
            return vo;
        }
        String host = uri.getHost();
        if (Fc.isBlank(host)) {
            vo.setReachable(false);
            vo.setMessage("地址缺少主机名，请填写完整地址，如 wss://host/path");
            return vo;
        }
        int port = uri.getPort() > 0 ? uri.getPort() : defaultPort(uri.getScheme());
        vo.setHost(host);
        vo.setPort(port);

        long dnsStart = System.nanoTime();
        InetAddress address;
        try {
            address = InetAddress.getByName(host);
        } catch (UnknownHostException e) {
            vo.setReachable(false);
            vo.setDnsMillis(elapsedMillis(dnsStart));
            vo.setMessage("域名解析失败：" + host);
            return vo;
        }
        vo.setDnsMillis(elapsedMillis(dnsStart));

        long connectStart = System.nanoTime();
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(address, port), PROBE_CONNECT_TIMEOUT_MS);
            vo.setConnectMillis(elapsedMillis(connectStart));
            vo.setReachable(true);
            vo.setMessage("TCP 可达（" + address.getHostAddress() + ":" + port + "），仅验证网络连通，未校验 Key 与模型名");
        } catch (IOException e) {
            vo.setConnectMillis(elapsedMillis(connectStart));
            vo.setReachable(false);
            String reason = e.getClass().getSimpleName();
            if (!Fc.isBlank(e.getMessage())) {
                reason += "：" + e.getMessage();
            }
            vo.setMessage("TCP 建连失败（" + host + ":" + port + "，" + PROBE_CONNECT_TIMEOUT_MS / 1000 + "s 超时）：" + reason);
        }
        return vo;
    }

    // ─────────────────────── 接入检测：DNS → TCP → Key 鉴权 → 模型名 ───────────────────────

    /** 鉴权阶段的连接超时：页面按钮触发的短操作，不能拖太久 */
    private static final Duration VERIFY_CONNECT_TIMEOUT = Duration.ofSeconds(3);
    /** 单次鉴权请求超时 */
    private static final Duration VERIFY_REQUEST_TIMEOUT = Duration.ofSeconds(5);
    /** 模型名不匹配时最多列出的可用项，避免弹窗里刷屏 */
    private static final int VERIFY_MODEL_SHOWN = 5;
    /** 模型列表响应解析（只在检测时用，不参与业务序列化） */
    private static final ObjectMapper VERIFY_MAPPER = JsonMapper.builder().build();
    private static final String STEP_DNS = "dns";
    private static final String STEP_TCP = "tcp";
    private static final String STEP_AUTH = "auth";
    private static final String STEP_MODEL = "model";

    @Override
    public ModelVerifyVO verify(Long id) {
        CallcenterAssert.notNull(id, CallcenterError.Business, "模型ID不能为空");
        ModelDO model = getById(id);
        CallcenterAssert.notNull(model, CallcenterError.Business, "模型不存在");

        ModelVerifyVO vo = new ModelVerifyVO();
        vo.setId(model.getId());
        vo.setName(model.getName());
        vo.setProvider(model.getProvider());
        vo.setProtocol(normalizeProtocol(model.getProtocol()));
        vo.setModel(model.getModel());
        vo.setUrl(model.getUrl());
        vo.setCheckedAt(LocalDateTime.now().format(PROBE_TIME_FORMAT));

        // 前两段复用 probe：同样的解析 + 建连逻辑，不重复做两遍
        ModelProbeVO probe = probe(id);
        vo.setHost(probe.getHost());
        vo.setPort(probe.getPort());
        boolean dnsOk = probe.getDnsMillis() != null && probe.getDnsMillis() >= 0;
        vo.getSteps().add(new CheckStep(STEP_DNS, "域名解析", dnsOk, probe.getDnsMillis(),
                dnsOk ? "解析到 " + probe.getHost() : "解析失败，详见 TCP 结论"));
        vo.getSteps().add(new CheckStep(STEP_TCP, "TCP 建连", probe.getReachable(), probe.getConnectMillis(),
                Boolean.TRUE.equals(probe.getReachable())
                        ? "端口可连（" + probe.getHost() + ":" + probe.getPort() + "）"
                        : probe.getMessage()));

        if (!Boolean.TRUE.equals(probe.getReachable())) {
            vo.getSteps().add(new CheckStep(STEP_AUTH, "Key 鉴权", null, -1L, "网络未通，跳过鉴权"));
            vo.getSteps().add(new CheckStep(STEP_MODEL, "模型名", null, -1L, "网络未通，跳过模型名校验"));
            vo.setHealthy(false);
            vo.setConclusion("网络层不通，Key 与模型名无法校验");
            vo.setAdvice("先修网络：确认域名拼写与端口、是否需要 IP 白名单；内网/VPC 地址要确认本机路由可达。");
            return vo;
        }

        AuthResult auth = probeAuth(model);
        vo.getSteps().add(new CheckStep(STEP_AUTH, "Key 鉴权", auth.ok(), auth.millis(), auth.detail()));
        // 级联没有"模型列表"可拉，模型名是随对话探测一起验掉的；其余协议仍走列表比对。
        // Key 没过就拿不到模型列表，这时候说"没有列表接口"会误导，要明确指出是被 Key 挡住的
        if (isChatProtocol(model.getProtocol())) {
            vo.getSteps().add(Boolean.TRUE.equals(auth.ok())
                    ? new CheckStep(STEP_MODEL, "模型名", true, -1L,
                            "对话探测已返回内容，模型标识「" + model.getModel() + "」被服务端接受")
                    : new CheckStep(STEP_MODEL, "模型名", null, -1L, "Key 鉴权未通过，模型名未校验"));
        } else {
            vo.getSteps().add(Boolean.FALSE.equals(auth.ok())
                    ? new CheckStep(STEP_MODEL, "模型名", null, -1L, "Key 鉴权未通过，拿不到模型列表，模型名未校验")
                    : checkModelName(model, auth.models()));
        }

        boolean healthy = !Boolean.FALSE.equals(auth.ok()) && !Boolean.FALSE.equals(stepOf(vo, STEP_MODEL).getOk());
        vo.setHealthy(healthy);
        conclude(vo);
        return vo;
    }

    /** 鉴权探测结果：ok 为 null 表示本协议下无法校验（页面显示"跳过"） */
    private record AuthResult(Boolean ok, long millis, String detail, List<String> models) {
        static AuthResult skipped(String detail) {
            return new AuthResult(null, -1L, detail, List.of());
        }
    }

    /** 按协议分流鉴权：HTTP 走模型列表，WS 走握手，级联/Chat 兼容真发一轮对话 */
    private AuthResult probeAuth(ModelDO model) {
        if (isChatProtocol(model.getProtocol())) {
            return probeAuthByChat(model);
        }
        String key = model.getApiKey();
        if (Fc.isBlank(key)) {
            return new AuthResult(Boolean.FALSE, -1L, "模型 Key 为空，无法鉴权", List.of());
        }
        URI uri;
        try {
            uri = URI.create(model.getUrl().trim());
        } catch (IllegalArgumentException e) {
            return AuthResult.skipped("地址格式不合法，跳过鉴权");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase();
        if ("wss".equals(scheme) || "ws".equals(scheme)) {
            return probeAuthByWebSocket(uri, key);
        }
        return probeAuthByModelList(uri, key);
    }

    /**
     * 级联模式鉴权：拿后台模型行的 url / apiKey / model 真发一轮对话。
     * <br/>
     * 级联的 ASR/TTS 段走独立的语音配置（ivr.dashscope），这里只验「大脑」；
     * Key 错、地址错、模型名不被认可，都会在这一次的返回里暴露出来。
     */
    private AuthResult probeAuthByChat(ModelDO model) {
        String key = model.getApiKey();
        if (Fc.isBlank(key)) {
            return new AuthResult(Boolean.FALSE, -1L, "模型 Key 为空，无法鉴权", List.of());
        }
        long start = System.nanoTime();
        try {
            OpenAiChatClient.ChatResult result = new OpenAiChatClient(VERIFY_MAPPER)
                    .chatWithUsage(model.getUrl(), key, model.getModel(),
                            List.of(Map.of("role", "user", "content", "你好，请只回复两个字：连通")), null);
            return new AuthResult(Boolean.TRUE, elapsedMillis(start),
                    "对话探测通过（模型回复 " + shorten(result.text(), 40) + "），Key、地址、模型名均可用",
                    List.of(model.getModel()));
        } catch (Exception e) {
            String msg = shorten(e.getMessage(), 120);
            boolean unauthorized = msg.contains("401") || msg.contains("403");
            if (unauthorized) {
                return new AuthResult(Boolean.FALSE, elapsedMillis(start),
                        "对话接口鉴权失败（" + msg + "）：Key 无效、已过期，或不属于当前业务空间", List.of());
            }
            return new AuthResult(Boolean.FALSE, elapsedMillis(start), "对话探测失败：" + msg, List.of());
        }
    }

    /**
     * HTTP 鉴权：拿 Key 拉一次模型列表
     * <br/>
     * 200 = Key 有效（顺带拿到模型名做下一段比对）；401/403 = Key 无效；
     * 404/405 = 这个网关没有模型列表接口，换候选地址再试，全都不行就标记"跳过"。
     */
    private AuthResult probeAuthByModelList(URI uri, String key) {
        long start = System.nanoTime();
        HttpClient client = HttpClient.newBuilder().connectTimeout(VERIFY_CONNECT_TIMEOUT).build();
        String lastError = null;
        for (String candidate : modelsUrlCandidates(uri)) {
            try {
                HttpRequest request = HttpRequest.newBuilder(URI.create(candidate))
                        .timeout(VERIFY_REQUEST_TIMEOUT)
                        .header("Authorization", "Bearer " + key)
                        .header("Accept", "application/json")
                        .GET()
                        .build();
                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
                int code = response.statusCode();
                if (code >= 200 && code < 300) {
                    List<String> models = parseModelIds(response.body());
                    return new AuthResult(Boolean.TRUE, elapsedMillis(start),
                            "鉴权通过（GET " + candidate + " → 200，返回 " + models.size() + " 个模型）", models);
                }
                if (code == 401 || code == 403) {
                    return new AuthResult(Boolean.FALSE, elapsedMillis(start),
                            "鉴权失败（HTTP " + code + "）：Key 无效、已过期，或不属于这个业务空间", List.of());
                }
                lastError = "GET " + candidate + " → HTTP " + code;
            } catch (Exception e) {
                lastError = "GET " + candidate + " → " + e.getClass().getSimpleName()
                        + (Fc.isBlank(e.getMessage()) ? "" : "：" + shorten(e.getMessage(), 80));
            }
        }
        return AuthResult.skipped("该地址没有可用的模型列表接口（" + (lastError == null ? "无候选" : lastError)
                + "），无法用 HTTP 校验 Key，只能靠真机拨测");
    }

    /**
     * WebSocket 鉴权：握手阶段就把 Key 送上去，服务端要么 101 要么 401
     * <br/>
     * 火山 Seeduplex 这类私有实时协议没有 HTTP 模型列表，握手是唯一低成本校验 Key 的手段。
     * 新版本控制台的 Key 若没开通对应服务，会在握手阶段被直接拒掉。
     */
    private AuthResult probeAuthByWebSocket(URI uri, String key) {
        long start = System.nanoTime();
        try {
            HttpClient client = HttpClient.newBuilder().connectTimeout(VERIFY_CONNECT_TIMEOUT).build();
            CompletableFuture<WebSocket> future = client.newWebSocketBuilder()
                    .header("X-Api-Key", key)
                    .connectTimeout(VERIFY_REQUEST_TIMEOUT)
                    .buildAsync(uri, new WebSocket.Listener() {
                    });
            WebSocket socket = future.get(VERIFY_REQUEST_TIMEOUT.toMillis() + 1000L, TimeUnit.MILLISECONDS);
            socket.sendClose(WebSocket.NORMAL_CLOSURE, "verify");
            return new AuthResult(Boolean.TRUE, elapsedMillis(start),
                    "WebSocket 握手成功（101），服务端接受了鉴权头", List.of());
        } catch (ExecutionException e) {
            Throwable cause = e.getCause() == null ? e : e.getCause();
            String msg = Fc.isBlank(cause.getMessage()) ? cause.getClass().getSimpleName() : cause.getMessage();
            boolean unauthorized = msg.contains("401") || msg.contains("403");
            if (unauthorized) {
                return new AuthResult(Boolean.FALSE, elapsedMillis(start),
                        "握手被拒（" + shorten(msg, 100) + "）：Key 无效，或该 Key 未开通此服务", List.of());
            }
            return AuthResult.skipped("握手未成功（" + shorten(msg, 100) + "），无法判定 Key；请核对地址与协议");
        } catch (Exception e) {
            return AuthResult.skipped("握手异常（" + e.getClass().getSimpleName() + "："
                    + shorten(e.getMessage(), 80) + "）");
        }
    }

    /**
     * 推导可能的模型列表地址（最多 3 个候选）
     * <br/>
     * 各家的 base 路径五花八门：`/compatible-mode/v1`、`/v1`、直接写端点、甚至带 query
     * （实时语音常见 `?model=xxx`）。这里统一合成候选，谁 200 就用谁。
     */
    private List<String> modelsUrlCandidates(URI uri) {
        String scheme = uri.getScheme() == null ? "https" : uri.getScheme().toLowerCase();
        String authority = uri.getRawAuthority() == null ? "" : uri.getRawAuthority();
        String path = uri.getPath() == null ? "" : uri.getPath();
        String origin = scheme + "://" + authority;
        List<String> candidates = new ArrayList<>(3);

        String replaced = path.replaceAll("/(chat/completions|completions|responses|realtime)$", "/models");
        if (!replaced.equals(path)) {
            candidates.add(origin + replaced);
        }
        int v1 = path.indexOf("/v1");
        if (v1 >= 0) {
            String prefix = path.substring(0, v1 + 3);
            candidates.add(origin + prefix + "/models");
        }
        candidates.add(origin + "/models");

        return new ArrayList<>(new LinkedHashSet<>(candidates)).stream().limit(3).toList();
    }

    /** 从模型列表响应里抽 id（兼容 data[] 与 models[] 两种形状） */
    private List<String> parseModelIds(String body) {
        List<String> ids = new ArrayList<>();
        if (Fc.isBlank(body)) {
            return ids;
        }
        try {
            JsonNode root = VERIFY_MAPPER.readTree(body);
            JsonNode array = root.path("data").isArray() ? root.path("data") : root.path("models");
            if (array.isArray()) {
                array.forEach(node -> {
                    String id = node.path("id").asText("");
                    if (!id.isBlank()) {
                        ids.add(id);
                    }
                });
            }
        } catch (Exception e) {
            log.debug("[Verify] 模型列表解析失败，按空列表处理：{}", e.getMessage());
        }
        return ids;
    }

    /** 第四段：模型名比对（没有列表就明确说"未校验"，绝不假装通过） */
    private CheckStep checkModelName(ModelDO model, List<String> available) {
        String target = model.getModel();
        if (available.isEmpty()) {
            return new CheckStep(STEP_MODEL, "模型名", null, -1L,
                    "该协议没有模型列表接口，模型名未校验（当前填的是 " + target + "）；以真机拨测为准");
        }
        if (available.stream().anyMatch(item -> item.equalsIgnoreCase(target))) {
            return new CheckStep(STEP_MODEL, "模型名", true, -1L, "服务端模型列表里存在 " + target);
        }
        List<String> shown = available.stream().limit(VERIFY_MODEL_SHOWN).toList();
        String more = available.size() > shown.size() ? " 等共 " + available.size() + " 个" : "";
        return new CheckStep(STEP_MODEL, "模型名", false, -1L,
                "服务端列表里没有「" + target + "」；可用：" + String.join(", ", shown) + more);
    }

    /** 汇总成一句人话结论 + 下一步建议 */
    private void conclude(ModelVerifyVO vo) {
        CheckStep auth = stepOf(vo, STEP_AUTH);
        CheckStep modelStep = stepOf(vo, STEP_MODEL);
        if (Boolean.FALSE.equals(auth.getOk())) {
            vo.setConclusion("Key 鉴权未通过");
            vo.setAdvice("核对三件事：Key 是否属于当前业务空间、是否被禁用、是否已开通对应服务"
                    + "（火山豆包语音要在「开通管理 → 端到端实时语音」单独开通）。");
            return;
        }
        if (Boolean.FALSE.equals(modelStep.getOk())) {
            vo.setConclusion("模型名不被服务端认可");
            vo.setAdvice("把模型标识改成列表里存在的值；改完再点一次检测即可确认。");
            return;
        }
        if (Boolean.TRUE.equals(auth.getOk()) && Boolean.TRUE.equals(modelStep.getOk())) {
            vo.setConclusion("网络、Key、模型名全部通过，可以拨测");
            vo.setAdvice("分机 2002 拨 8888 打一通，观察日志里的 [Realtime] 行。");
            return;
        }
        vo.setConclusion("网络与 Key 均通，模型名无法比对（该协议无列表接口）");
        vo.setAdvice("直接拨测一次；若失败，优先核对模型标识与音色 ID。");
    }

    private CheckStep stepOf(ModelVerifyVO vo, String code) {
        return vo.getSteps().stream()
                .filter(item -> code.equals(item.getCode()))
                .findFirst()
                .orElse(new CheckStep(code, code, null, -1L, "未执行"));
    }

    /** 协议为空按 openai-realtime 处理，与适配器工厂的兜底保持一致 */
    private String normalizeProtocol(String protocol) {
        return Fc.isBlank(protocol) ? "openai-realtime" : protocol.trim();
    }

    /**
     * 对话段为 HTTP Chat Completions 的协议（级联 / OpenAI Chat 兼容），
     * 两者都没有模型列表语义，检测方式都是真发一轮对话。
     */
    private boolean isChatProtocol(String protocol) {
        String value = normalizeProtocol(protocol);
        return "cascaded".equals(value) || OpenAiChatAdapter.PROTOCOL.equals(value);
    }

    /** 截断异常消息，避免把网关原始报文整段铺到页面上 */
    private String shorten(String text, int max) {
        if (text == null) {
            return "";
        }
        String flat = text.replaceAll("\\s+", " ").trim();
        return flat.length() <= max ? flat : flat.substring(0, max) + "…";
    }

    private int defaultPort(String scheme) {
        if (Fc.isBlank(scheme)) {
            return 80;
        }
        return switch (scheme.trim().toLowerCase()) {
            case "https", "wss" -> 443;
            default -> 80;
        };
    }

    private long elapsedMillis(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000L;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean create(ModelDO model) {
        model.setId(null);
        normalize(model);
        CallcenterAssert.isTrue(!Fc.isBlank(model.getApiKey()), CallcenterError.Business, "模型KEY不能为空");
        checkUnique(model.getName(), null);
        return save(model);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean update(ModelDO model) {
        CallcenterAssert.notNull(model.getId(), CallcenterError.Business, "模型ID不能为空");
        ModelDO existing = getById(model.getId());
        CallcenterAssert.notNull(existing, CallcenterError.Business, "模型不存在");
        normalize(model);
        // 编辑时 Key 留空表示沿用原值，updateById 会跳过 null 字段
        if (Fc.isBlank(model.getApiKey())) {
            model.setApiKey(null);
        }
        checkUnique(model.getName(), model.getId());
        return updateById(model);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        ModelDO existing = getById(id);
        CallcenterAssert.notNull(existing, CallcenterError.Business, "模型不存在");

        List<AgentDO> agents = callAgentDao.list(Wrappers.getQueryWrapper().eq(AgentDO::getModelId, id));
        CallcenterAssert.isTrue(agents.isEmpty(), CallcenterError.Business,
                "还有 " + agents.size() + " 个智能体在使用该模型，请先调整智能体模型");

        List<ModelVoiceDO> voices = modelVoiceDao.list(Wrappers.getQueryWrapper().eq(ModelVoiceDO::getModelId, id));
        CallcenterAssert.isTrue(voices.isEmpty(), CallcenterError.Business,
                "该模型下还有 " + voices.size() + " 个音色，请先删除音色");

        return removeById(id);
    }

    @Override
    public List<SelectCodeVo> dropdown() {
        return callModelDao.dropdown(Map.of());
    }

    @Override
    public Pg<ModelVoiceVO> pageVoices(ModelVoiceQueryVO query) {
        Pg<ModelVoiceDO> pg = modelVoiceDao.page(query);
        List<ModelVoiceVO> list = pg.getList().stream().map(this::toVoiceVO).toList();
        return Pg.of(pg.getTotal(), list);
    }

    @Override
    public ModelVoiceVO voiceDetail(Long id) {
        CallcenterAssert.notNull(id, CallcenterError.Business, "音色ID不能为空");
        ModelVoiceDO voice = modelVoiceDao.getById(id);
        CallcenterAssert.notNull(voice, CallcenterError.Business, "音色不存在");
        return toVoiceVO(voice);
    }

    /** DO → 音色 VO：只带页面字段，基类内部字段不出网 */
    private ModelVoiceVO toVoiceVO(ModelVoiceDO voice) {
        ModelVoiceVO vo = new ModelVoiceVO();
        vo.setId(voice.getId());
        vo.setName(voice.getName());
        vo.setDescription(voice.getDescription());
        vo.setModelId(voice.getModelId());
        vo.setVoiceFile(voice.getVoiceFile());
        vo.setVoiceId(voice.getVoiceId());
        vo.setCreateType(voice.getCreateType());
        vo.setCreateTime(voice.getCreateTime());
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean createVoice(ModelVoiceDO voice) {
        voice.setId(null);
        normalizeVoice(voice);
        checkVoiceUnique(voice.getModelId(), voice.getVoiceId(), null);
        return modelVoiceDao.save(voice);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateVoice(ModelVoiceDO voice) {
        CallcenterAssert.notNull(voice.getId(), CallcenterError.Business, "音色ID不能为空");
        ModelVoiceDO existing = modelVoiceDao.getById(voice.getId());
        CallcenterAssert.notNull(existing, CallcenterError.Business, "音色不存在");
        normalizeVoice(voice);
        checkVoiceUnique(voice.getModelId(), voice.getVoiceId(), voice.getId());
        return modelVoiceDao.updateById(voice);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteVoice(Long id) {
        ModelVoiceDO existing = modelVoiceDao.getById(id);
        CallcenterAssert.notNull(existing, CallcenterError.Business, "音色不存在");

        List<AgentDO> agents = callAgentDao.list(Wrappers.getQueryWrapper()
                .eq(AgentDO::getModelId, existing.getModelId())
                .eq(AgentDO::getVoice, existing.getVoiceId()));
        CallcenterAssert.isTrue(agents.isEmpty(), CallcenterError.Business,
                "还有 " + agents.size() + " 个智能体在使用该音色，请先调整智能体音色");

        return modelVoiceDao.removeById(id);
    }

    private void normalizeVoice(ModelVoiceDO voice) {
        voice.setName(Fc.isBlank(voice.getName()) ? null : voice.getName().trim());
        // call_model_voice.description 是 NOT NULL 且无默认值，留空要写空串，不能写 null
        voice.setDescription(Fc.isBlank(voice.getDescription()) ? "" : voice.getDescription().trim());
        voice.setVoiceId(Fc.isBlank(voice.getVoiceId()) ? null : voice.getVoiceId().trim());
        voice.setVoiceFile(Fc.isBlank(voice.getVoiceFile()) ? null : voice.getVoiceFile().trim());
        CallcenterAssert.notNull(voice.getModelId(), CallcenterError.Business, "所属模型不能为空");
        CallcenterAssert.notNull(getById(voice.getModelId()), CallcenterError.Business, "所属模型不存在");
        CallcenterAssert.notNull(voice.getCreateType(), CallcenterError.Business, "创建类型不能为空");
        CallcenterAssert.isTrue(voice.getCreateType() >= 0 && voice.getCreateType() <= 2, CallcenterError.Business,
                "创建类型只支持 0 模型内置、1 音色克隆、2 音色设计");
        CallcenterAssert.notNull(voice.getVoiceId(), CallcenterError.Business, "音色ID（传给模型的值）不能为空");
        // 音色文件只用于试听与克隆留档，火山等厂商只认音色ID，允许留空
    }

    /** 同一模型下 voiceId 是模型侧的唯一标识，重复会导致智能体选音色时混淆 */
    private void checkVoiceUnique(Long modelId, String voiceId, Long excludeId) {
        QueryWrapper wrapper = Wrappers.getQueryWrapper()
                .eq(ModelVoiceDO::getModelId, modelId)
                .eq(ModelVoiceDO::getVoiceId, voiceId);
        if (Fc.notNull(excludeId)) {
            wrapper.ne(ModelVoiceDO::getId, excludeId);
        }
        CallcenterAssert.isTrue(modelVoiceDao.list(wrapper).isEmpty(), CallcenterError.Business,
                "该模型下已存在相同的音色ID：" + voiceId);
    }

    private void normalize(ModelDO model) {
        model.setName(Fc.isBlank(model.getName()) ? null : model.getName().trim());
        model.setProvider(Fc.isBlank(model.getProvider()) ? null : model.getProvider().trim());
        model.setModel(Fc.isBlank(model.getModel()) ? null : model.getModel().trim());
        model.setApiKey(Fc.isBlank(model.getApiKey()) ? null : model.getApiKey().trim());
        String url = Fc.isBlank(model.getUrl()) ? null : model.getUrl().trim();
        CallcenterAssert.notNull(url, CallcenterError.Business, "模型地址不能为空");
        CallcenterAssert.isTrue(url.matches("^(https?|wss?)://.*"), CallcenterError.Business,
                "模型地址必须是 http(s):// 或 ws(s):// 开头");
        model.setUrl(url);
    }

    private void checkUnique(String name, Long excludeId) {
        QueryWrapper wrapper = Wrappers.getQueryWrapper().eq(ModelDO::getName, name);
        if (Fc.notNull(excludeId)) {
            wrapper.ne(ModelDO::getId, excludeId);
        }
        CallcenterAssert.isTrue(callModelDao.list(wrapper).isEmpty(), CallcenterError.Business,
                "模型名称已存在：" + name);
    }
}
