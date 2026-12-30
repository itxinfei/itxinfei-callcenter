package com.itxinfei.callcenter.aster.controller;

import com.itxinfei.callcenter.aster.service.ICallInfoService;
import com.itxinfei.callcenter.resource.api.feign.FileClient;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import com.itxinfei.callcenter.platform.controller.BaseController;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.aster.support.RecordUploadFailCounter;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.regex.Pattern;

@Slf4j
@Tag(name = "录音接口")
@RestController
@Validated
@RequiredArgsConstructor
@RequestMapping("/record")
public class RecordController extends BaseController {

    /**
     * recordId 是 Asterisk MixMonitor 的 id，实际形如 {@code 6b08463d051a3438ef6a6266}。
     * 这里只做粗校验，挡住空值、超长和带特殊字符的异常请求，不做严格格式绑定，
     * 避免不同 Asterisk 版本 uniqueid 形态变化时误杀真实录音。
     */
    private static final Pattern RECORD_ID_PATTERN = Pattern.compile("^[0-9a-zA-Z._-]{8,64}$");

    /** 录音回传共享令牌请求头，由 Asterisk dialplan 的 curl 携带 */
    private static final String RECORD_TOKEN_HEADER = "X-Record-Token";

    private final FileClient fileClient;
    private final ICallInfoService callInfoService;
    private final RecordUploadFailCounter failCounter;

    /**
     * 允许调用录音回传的来源 IP，逗号分隔。
     * 未配置时一律拒绝，避免漏配变成对外裸奔的上传口；配置后仍需令牌校验（若配了令牌）。
     */
    @Value("${asterisk.record.allow-ips:}")
    private String allowIps;

    /**
     * 录音回传共享令牌，Asterisk dialplan curl 通过 {@code X-Record-Token} 携带。
     * 留空 = 不启用（维持仅来源白名单的口径，便于 dialplan 升级期平滑过渡）；
     * 一旦配置，来源白名单与令牌必须同时通过，白名单不再是唯一的门。
     */
    @Value("${asterisk.record.token:}")
    private String recordToken;

    /**
     * 受信代理（前置网关）出口 IP，逗号分隔；只有直连对端命中时才采信 X-Forwarded-For。
     * 留空 = 完全不看转发头（默认），此时仅认 socket 真实地址。
     */
    @Value("${asterisk.record.trusted-proxies:}")
    private String trustedProxies;

    /** 录音文件最大字节数，默认 64MB */
    @Value("${asterisk.record.max-file-size:67108864}")
    private long maxFileSize;

    @SneakyThrows
    @Operation(summary = "录音回传", description = "Asterisk 录音结束后通过 curl 推送完整录音，上传外部存储并回写文件ID；同一录音ID重复上传不会重复落存储。<br/>" +
            "安全：来源 IP 需在 asterisk.record.allow-ips 内；配置了 asterisk.record.token 时还必须携带请求头 X-Record-Token。")
    @PostMapping(value = "upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public R<Void> upload(@Parameter(description = "录音ID") @RequestParam(value = "recordId", required = true) String recordId,
                          @Parameter(description = "录音文件") @RequestPart("file") MultipartFile file,
                          HttpServletRequest request) {
        String rid = Fc.isBlank(recordId) ? "" : recordId.trim();
        String remote = request.getRemoteAddr();
        String source = resolveSource(remote, request);
        log.info("[Record] 收到上传请求==>>remote={}, source={}, recordId={}, allowIps={}", remote, source, rid, allowIps);
        if (!sourceAllowed(source)) {
            log.warn("[Record] 来源不允许，拒绝上传==>>remote={}, source={}, recordId={}", remote, source, rid);
            failCounter.increment(RecordUploadFailCounter.REASON_SOURCE_DENIED);
            return R.fail("来源不允许");
        }
        if (!tokenAllowed(request)) {
            log.warn("[Record] 令牌校验未通过，拒绝上传==>>remote={}, source={}, recordId={}, tokenConfigured={}",
                    remote, source, rid, Fc.isNotBlank(recordToken));
            failCounter.increment(RecordUploadFailCounter.REASON_TOKEN_INVALID);
            return R.fail("录音回传令牌错误");
        }
        if (!RECORD_ID_PATTERN.matcher(rid).matches()) {
            log.warn("[Record] 录音ID格式不对，拒绝上传==>>recordId={}", recordId);
            failCounter.increment(RecordUploadFailCounter.REASON_ID_FORMAT);
            return R.fail("录音ID格式不对");
        }
        if (file == null || file.isEmpty()) {
            log.warn("[Record] 录音文件为空，拒绝上传==>>recordId={}", rid);
            failCounter.increment(RecordUploadFailCounter.REASON_FILE_EMPTY);
            return R.fail("录音文件为空");
        }
        if (file.getSize() > maxFileSize) {
            log.warn("[Record] 录音文件超限，拒绝上传==>>recordId={}, size={}, max={}", rid, file.getSize(), maxFileSize);
            failCounter.increment(RecordUploadFailCounter.REASON_FILE_TOO_LARGE);
            return R.fail("录音文件超过大小限制");
        }

        // 幂等：Asterisk 传输超时重试、补传脚本重跑都会拿同一个 recordId 再传一次。
        // 对象已经落过存储就不再写第二份，只重试一次回写，避免堆孤儿文件。
        Long uploaded = callInfoService.getUploadedFileId(rid);
        if (uploaded != null) {
            log.info("[Record] 重复上传，跳过落存储，仅重试回写==>>recordId={}, fileId={}", rid, uploaded);
            callInfoService.saveFile(uploaded, rid);
            failCounter.markSuccess();
            return R.ok();
        }

        R<Long> r = fileClient.uploadByte(file.getBytes(), file.getOriginalFilename());
        if (!r.isStatus()) {
            failCounter.increment(RecordUploadFailCounter.REASON_STORAGE_FAILED);
            return R.fail(r.getMessage());
        }
        callInfoService.saveFile(r.getData(), rid);
        failCounter.markSuccess();
        return R.ok();
    }

    /**
     * 补传脚本失败上报：{@code reupload-record.sh} 重跑后仍失败的录音（exit 3）由此计入同一失败率。
     *
     * <p>为什么单独开口子：脚本在 Asterisk 宿主机跑，没有 Redis 访问权，也不该为计数再引一套 SDK；
     * HTTP 是最短路径。安全口径与上传接口一致——来源必须在 {@code asterisk.record.allow-ips} 内，
     * 配置了令牌时也必须带 {@code X-Record-Token}；reason 只接受白名单常量，非法值按参数错误拒绝。</p>
     */
    @SneakyThrows
    @Operation(summary = "补传失败计数上报", description = "供 scripts/deploy/asterisk/reupload-record.sh 的 exit 3 分支调用，计入录音回传失败率；安全口径与录音上传一致（来源白名单 + 可选令牌）")
    @PostMapping(value = "internal/mark-fail")
    public R<Void> markFail(@Parameter(description = "失败原因") @RequestParam("reason") String reason,
                            HttpServletRequest request) {
        String remote = request.getRemoteAddr();
        String source = resolveSource(remote, request);
        if (!sourceAllowed(source)) {
            log.warn("[Record] 失败计数上报来源不允许==>>remote={}, source={}", remote, source);
            return R.fail("来源不允许");
        }
        if (!tokenAllowed(request)) {
            log.warn("[Record] 失败计数上报令牌校验未通过==>>remote={}, source={}", remote, source);
            return R.fail("录音回传令牌错误");
        }
        if (!KNOWN_REASONS.contains(reason)) {
            return R.fail("未知失败原因");
        }
        failCounter.increment(reason);
        log.info("[Record] 补传失败计数已上报==>>reason={}, source={}", reason, source);
        return R.ok();
    }

    /** 允许上报的原因白名单：与 {@link RecordUploadFailCounter} 常量一致 */
    private static final java.util.Set<String> KNOWN_REASONS = java.util.Set.of(
            RecordUploadFailCounter.REASON_REUPLOAD_FAILED,
            RecordUploadFailCounter.REASON_STORAGE_FAILED,
            RecordUploadFailCounter.REASON_SOURCE_DENIED);

    /**
     * 解析真实来源 IP：直连时就是 socket 对端；经受信代理转发时取 X-Forwarded-For 链尾。
     * <p>只认 trustedProxies 里的对端——客户端自带的转发头不能影响判定，否则白名单变公网后门。</p>
     */
    private String resolveSource(String remote, HttpServletRequest request) {
        if (Fc.isBlank(trustedProxies) || Fc.isBlank(remote)) {
            return remote;
        }
        boolean trusted = Arrays.stream(trustedProxies.split(","))
                .map(String::trim)
                .filter(Fc::isNotBlank)
                .anyMatch(proxy -> proxy.equals(remote));
        if (!trusted) {
            return remote;
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (Fc.isBlank(forwarded)) {
            return remote;
        }
        // 反向代理把客户端地址追加在链尾；链尾才是直连对端写下的可信值，链首可被客户端伪造
        String[] hops = forwarded.split(",");
        for (int i = hops.length - 1; i >= 0; i--) {
            String candidate = hops[i].trim();
            if (Fc.isNotBlank(candidate)) {
                return candidate;
            }
        }
        return remote;
    }

    /**
     * 来源 IP 是否在白名单里。未配置白名单视为全部拒绝；配了令牌时还需通过 {@link #tokenAllowed}。
     */
    private boolean sourceAllowed(String source) {
        if (Fc.isBlank(allowIps)) {
            log.warn("[Record] 未配置 asterisk.record.allow-ips，来源限制无法生效，拒绝上传==>>source={}", source);
            return false;
        }
        if (Fc.isBlank(source)) {
            return false;
        }
        return Arrays.stream(allowIps.split(","))
                .map(String::trim)
                .filter(Fc::isNotBlank)
                .anyMatch(ip -> ip.equals(source));
    }

    /**
     * 录音回传令牌校验。未配置 {@code asterisk.record.token} 时直接放行（平滑过渡）；
     * 配置后必须携带 {@code X-Record-Token} 且与配置值逐字节相同，与来源白名单构成双因子。
     *
     * <p>用 {@link MessageDigest#isEqual} 做常量时间比较，避免按字符短路比较带来的时序侧信道；
     * 令牌只写日志的「是否已配置」，不回显请求值。</p>
     */
    private boolean tokenAllowed(HttpServletRequest request) {
        if (Fc.isBlank(recordToken)) {
            return true;
        }
        String provided = request.getHeader(RECORD_TOKEN_HEADER);
        if (Fc.isBlank(provided)) {
            return false;
        }
        return MessageDigest.isEqual(recordToken.getBytes(StandardCharsets.UTF_8),
                provided.trim().getBytes(StandardCharsets.UTF_8));
    }

}
