package com.itxinfei.callcenter.aster.service.support;

import cn.hutool.core.util.StrUtil;
import lombok.extern.slf4j.Slf4j;

import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;

/**
 * Webhook 推送地址安全校验：拦截 SSRF（服务端请求伪造）。
 *
 * <p>租户可任意填写推送地址，若不校验就能让服务端去访问内网、回环与云元数据地址
 * （如 {@code http://169.254.169.254/} 读实例凭据）。校验分两层：</p>
 * <ul>
 *     <li>语法层：必须 http/https，host 不能为空；</li>
 *     <li>网络层：把 host 解析成全部 IP 后逐个判黑名单，任一命中即拒绝。
 *         只判字符串前缀挡不住 {@code http://2130706433/} 这类写法，必须先解析。</li>
 * </ul>
 *
 * <p>已知残余风险：DNS 重绑定（校验时解析到公网 IP、真正建连时解析到内网）——
 * 本次先解决「直填内网地址」，彻底封堵需在连接层绑定已校验的 IP，留作后续观察项。</p>
 *
 * @author itxinfei
 */
@Slf4j
public class WebhookUrlValidator {

    /** 是否放行回环地址（仅单测/本地联调用，生产保持 false） */
    private boolean allowLoopback;

    /**
     * 是否强制 https。公网 http 地址无传输加密，事件报文与签名会在链路上明文暴露；
     * 生产应置 true（{@code itxinfei-callcenter.webhook.require-https}）。
     * 默认 false 是为了本地/内网联调不被卡死，此时靠 allowLoopback=false 拦住回环。
     */
    private boolean requireHttps;

    public void setAllowLoopback(boolean allowLoopback) {
        this.allowLoopback = allowLoopback;
    }

    public void setRequireHttps(boolean requireHttps) {
        this.requireHttps = requireHttps;
    }

    /**
     * 校验通过返回 {@code null}，否则返回可读的拒绝原因。
     */
    public String rejectReason(String raw) {
        String url = StrUtil.trim(raw);
        if (StrUtil.isEmpty(url)) {
            return "推送地址为空";
        }
        URI uri;
        try {
            uri = URI.create(url);
        } catch (Exception exception) {
            return "推送地址不是合法 URL";
        }
        String scheme = uri.getScheme();
        if (scheme == null || (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))) {
            return "推送地址只支持 http/https";
        }
        if ("http".equalsIgnoreCase(scheme) && requireHttps) {
            return "推送地址必须使用 https";
        }
        String host = uri.getHost();
        if (StrUtil.isEmpty(host)) {
            // IPv6 字面量 URI.getHost() 会带方括号；此时从 authority 里剥出来再试
            host = stripBrackets(uri.getAuthority());
            if (StrUtil.isEmpty(host)) {
                return "推送地址缺少主机名";
            }
        } else {
            host = stripBrackets(host);
        }
        InetAddress[] addresses;
        try {
            addresses = InetAddress.getAllByName(host);
        } catch (UnknownHostException exception) {
            return "推送地址无法解析：" + host;
        }
        if (addresses.length == 0) {
            return "推送地址无法解析：" + host;
        }
        for (InetAddress address : addresses) {
            String reason = rejectAddress(address.getAddress(), host);
            if (reason != null) {
                log.warn("[Webhook] 拒绝不安全推送地址 url={} ip={} 原因={}", url, address.getHostAddress(), reason);
                return reason;
            }
        }
        return null;
    }

    /** 校验不过直接抛异常，保存/修改订阅时给出业务错误 */
    public void validate(String raw) {
        String reason = rejectReason(raw);
        if (reason != null) {
            throw new IllegalArgumentException(reason);
        }
    }

    private String stripBrackets(String value) {
        if (value == null) {
            return null;
        }
        if (value.startsWith("[") && value.endsWith("]")) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }

    /** 命中黑名单返回原因，否则 null；allowLoopback 时只放行回环，其余内网/保留段照拒 */
    private String rejectAddress(byte[] bytes, String host) {
        if (bytes.length == 4) {
            int b0 = bytes[0] & 0xff;
            int b1 = bytes[1] & 0xff;
            if (allowLoopback && b0 == 127) {
                return null;
            }
            if (b0 == 0 || b0 == 10 || b0 == 127) {
                return "拒绝内网/回环地址：" + host;
            }
            if (b0 == 100 && (b1 & 0xc0) == 64) {
                return "拒绝运营商级内网地址：" + host;
            }
            if (b0 == 169 && b1 == 254) {
                return "拒绝链路本地/云元数据地址：" + host;
            }
            if (b0 == 172 && (b1 & 0xf0) == 16) {
                return "拒绝内网地址：" + host;
            }
            if (b0 == 192 && b1 == 168) {
                return "拒绝内网地址：" + host;
            }
            if (b0 >= 224) {
                return "拒绝组播/保留地址：" + host;
            }
            return null;
        }
        if (bytes.length == 16) {
            boolean loopback = true;
            for (int i = 0; i < 15; i++) {
                if (bytes[i] != 0) {
                    loopback = false;
                    break;
                }
            }
            if (loopback && bytes[15] == 1) {
                return allowLoopback ? null : "拒绝回环地址：" + host;
            }
            // IPv4-mapped：::ffff:a.b.c.d，取出后 4 字节按 IPv4 再判一次
            boolean mapped = true;
            for (int i = 0; i < 10; i++) {
                if (bytes[i] != 0) {
                    mapped = false;
                    break;
                }
            }
            if (mapped && bytes[10] == (byte) 0xff && bytes[11] == (byte) 0xff) {
                return rejectAddress(new byte[]{bytes[12], bytes[13], bytes[14], bytes[15]}, host);
            }
            int b0 = bytes[0] & 0xff;
            if ((b0 & 0xfe) == 0xfc) {
                return "拒绝内网地址：" + host;
            }
            if (b0 == 0xfe && (bytes[1] & 0xc0) == 0x80) {
                return "拒绝链路本地地址：" + host;
            }
            if (b0 == 0xff) {
                return "拒绝组播地址：" + host;
            }
            return null;
        }
        return "拒绝非法地址：" + host;
    }
}
