package com.itxinfei.callcenter.aster.internal.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Asterisk ARI（REST 接口）配置。
 * <p>用于通道级保持/静音：相比 AMI Redirect 拆桥重定向，ARI 不拆桥，客户侧听不到
 * 100–300ms 的断音。需要 Asterisk 的 ari.conf 里配置好用户（见部署镜像 conf）。</p>
 * <p><b>适用前提（硬约束）</b>：ARI 的 {@code /channels/{id}/moh}、{@code /mute} 只对
 * 「正在某个 Stasis 应用里」的通道生效，传统 dialplan 建立的通道一律返回
 * {@code 409 Channel not in Stasis application}（2027-01-02 在 88 实测确认：
 * {@code ari show apps} 为空、dialplan 无 Stasis 调用）。因此本项目当前话务形态下
 * 保持/静音只能走 AMI Redirect 回退路径，本配置默认关闭；仅当未来话务迁移到
 * Stasis 应用时才打开。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@ConfigurationProperties(prefix = "asterisk.ari")
@Data
public class AsteriskAriProperties {

    /**
     * 是否启用 ARI 保持。默认关闭：通道级 moh/mute 要求通道在 Stasis 应用内（见类注释），
     * 本项目 dialplan 话务下开启只会拿到 409，保持由 AMI Redirect 回退路径完成。
     * 关闭或调用失败时回退 AMI Redirect 旧路径，功能不中断。
     */
    private Boolean enabled = false;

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
