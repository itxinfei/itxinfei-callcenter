package com.qidiangk.smart.aster.pojo.vo.seat;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 分机注册凭据
 * <p>
 * 只在绑定/重置密码时下发一次，前端需要提示坐席保存到话机或软电话。
 *
 * @author 心飞
 */
@Data
public class ExtensionCredentialVO {

    @Schema(description = "分机号")
    private String extension;

    @Schema(description = "SIP 用户名，与分机号一致")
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
