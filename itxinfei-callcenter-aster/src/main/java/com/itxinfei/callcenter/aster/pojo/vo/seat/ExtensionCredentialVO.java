package com.itxinfei.callcenter.aster.pojo.vo.seat;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 分机注册凭据
 * <p>
 * 只在绑定/重置密码时下发一次，前端需要提示坐席保存到话机或软电话。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class ExtensionCredentialVO {

    @Schema(description = "逻辑分机号，坐席使用的号码")
    private String extension;

    @Schema(description = "Asterisk 物理端点 ID，非默认租户带租户前缀")
    private String endpointId;

    @Schema(description = "SIP 用户名，等于物理端点 ID")
    private String username;

    @Schema(description = "SIP 密码")
    private String password;

    @Schema(description = "传输方式，如 transport-udp")
    private String transport;

    @Schema(description = "注册上下文")
    private String context;

    @Schema(description = "是否复用了已存在的分机")
    private Boolean reused;
}
