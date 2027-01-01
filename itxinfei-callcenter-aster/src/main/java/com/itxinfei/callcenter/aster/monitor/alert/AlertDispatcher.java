package com.itxinfei.callcenter.aster.monitor.alert;

import cn.hutool.json.JSONUtil;
import com.itxinfei.callcenter.aster.config.CallcenterAlertProperties;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.util.support.mail.MailHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 告警通知发送：webhook + 邮件双通道，任一通道没配就静默跳过。
 *
 * <p>通道失败只记日志、不抛异常——告警本身不能因为「通知发不出去」把采样任务带崩。
 * 邮件配置不全会抛 {@code IllegalStateException}（见 {@link MailHelper}），这里统一吞掉并提示口径。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AlertDispatcher {

    /** 处置入口：实时大屏，运维看到告警后第一站 */
    private static final String HANDLE_PATH = "/monitor/realtime";

    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .build();

    private final MailHelper mailHelper;
    private final CallcenterAlertProperties properties;

    /**
     * 发送一条告警（或恢复）通知。
     *
     * @param sample    命中的指标样本
     * @param recovered true=恢复通知
     */
    public void dispatch(AlertMetric.Sample sample, boolean recovered) {
        String title = recovered ? "【已恢复】" : "【告警】";
        String subject = title + sample.name() + " - " + hostname();
        String content = buildContent(sample, recovered);
        sendWebhook(subject, content, sample, recovered);
        sendMail(subject, content);
    }

    private String buildContent(AlertMetric.Sample sample, boolean recovered) {
        StringBuilder sb = new StringBuilder();
        sb.append(recovered ? "指标已恢复正常：" : "指标触发阈值：").append(sample.name()).append('\n');
        sb.append("当前值：").append(sample.value()).append("，阈值：").append(sample.threshold())
                .append(sample.lowerIsWorse() ? "（低于即异常）" : "（达到即异常）").append('\n');
        if (Fc.isNotBlank(sample.detail())) {
            sb.append("说明：").append(sample.detail()).append('\n');
        }
        sb.append("实例：").append(hostname()).append('\n');
        sb.append("时间：").append(LocalDateTime.now()).append('\n');
        sb.append("处置：").append(HANDLE_PATH);
        return sb.toString();
    }

    private void sendWebhook(String subject, String content, AlertMetric.Sample sample, boolean recovered) {
        String url = properties.getWebhookUrl();
        if (Fc.isBlank(url)) {
            return;
        }
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("instance", hostname());
            body.put("metric", sample.name());
            body.put("value", sample.value());
            body.put("threshold", sample.threshold());
            body.put("recovered", recovered);
            body.put("subject", subject);
            body.put("content", content);
            body.put("time", LocalDateTime.now().toString());
            body.put("handlePath", HANDLE_PATH);

            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(5))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(JSONUtil.toJsonStr(body), StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 300) {
                log.warn("[告警] webhook 返回非 2xx==>>url={}, status={}", url, response.statusCode());
            } else {
                log.info("[告警] webhook 已发送==>>metric={}, recovered={}, status={}",
                        sample.name(), recovered, response.statusCode());
            }
        } catch (Exception e) {
            log.error("[告警] webhook 发送失败==>>url={}", url, e);
        }
    }

    private void sendMail(String subject, String content) {
        String to = properties.getEmailTo();
        if (Fc.isBlank(to)) {
            return;
        }
        try {
            mailHelper.sendText(to, subject, content);
            log.info("[告警] 邮件已发送==>>to={}, subject={}", to, subject);
        } catch (Exception e) {
            // 多为 itxinfei-callcenter.mail 的 host/from/user/pass 未配全，属预期跳过而非故障
            log.warn("[告警] 邮件发送失败（检查 itxinfei-callcenter.mail 配置）==>>to={}, err={}", to, e.getMessage());
        }
    }

    private String hostname() {
        try {
            String name = InetAddress.getLocalHost().getHostName();
            return Fc.isBlank(name) ? "unknown" : name;
        } catch (Exception e) {
            String env = System.getenv("HOSTNAME");
            return Fc.isBlank(env) ? "unknown" : env;
        }
    }
}
