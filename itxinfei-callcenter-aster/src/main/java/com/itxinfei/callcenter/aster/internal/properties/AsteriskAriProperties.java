package com.itxinfei.callcenter.aster.internal.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Asterisk ARI（REST 接口）配置。
 * <p>用于通道级保持/静音：相比 AMI Redirect 拆桥重定向，ARI 不拆桥，客户侧听不到
 * 100–300ms 的断音。需要 Asterisk 的 ari.conf 里配置好用户（见部署镜像 conf）。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@ConfigurationProperties(prefix = "asterisk.ari")
@Data
public class AsteriskAriProperties {

    /**
     * 是否启用 ARI 保持。关闭或调用失败时回退 AMI Redirect 旧路径，功能不中断。
     */
    private Boolean enabled = true;

    /**
     * ARI 地址，默认与 AMI 同机
     */
    private String host;

    /**
     * ARI HTTP 端口，与 Asterisk http.conf 的 bindport 一致（镜像默认 8092）
     */
    private Integer port = 8092;

    /**
     * ARI 用户名，对应 ari.conf 里的 [itxinfei-callcenter]
     */
    private String username = "itxinfei-callcenter";

    /**
     * ARI 密码。不设默认值：必须由 asterisk.ari.password 注入，未配置则认证失败而不是拿弱口令直连
     */
    private String password;

    /**
     * 单次调用超时（毫秒），保持是同步操作，超时要短，失败快速回退
     */
    private Integer timeoutMs = 2000;

}
