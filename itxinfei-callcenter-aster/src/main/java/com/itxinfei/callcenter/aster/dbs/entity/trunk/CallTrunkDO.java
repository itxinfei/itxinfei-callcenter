package com.itxinfei.callcenter.aster.dbs.entity.trunk;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import com.itxinfei.callcenter.aster.constants.TrunkConnectTypeEnum;
import com.itxinfei.callcenter.aster.constants.TrunkEndpoint;
import com.itxinfei.callcenter.aster.constants.TrunkTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import com.itxinfei.callcenter.platform.dbs.entity.TenantEntity;

/**
 * 线路中继
 * <p>
 * 业务配置保存在本表，实际生效配置由 {@code TrunkProvisioner} 写入 Asterisk realtime：
 * 端点 ID 固定为 {@code trunk_<id>}，与 {@code PJSIP/<号码>@trunk_<id>} 的外呼拨号串对应。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_trunk")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class CallTrunkDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "中继ID")
    private Long id;

    @NotBlank(message = "中继名称不能为空")
    @Schema(description = "中继名称")
    private String name;

    @Schema(description = "用途 1:呼入 2:呼出 3:双向")
    private TrunkTypeEnum trunkType;

    @Schema(description = "对接方式 1:IP对接 2:账号认证")
    private TrunkConnectTypeEnum connectType;

    @NotBlank(message = "对端地址不能为空")
    @Schema(description = "对端地址：IP/CIDR 或域名")
    private String host;

    @Schema(description = "对端端口")
    private Integer port;

    @Schema(description = "传输协议 udp/tcp/tls")
    private String transport;

    @Schema(description = "线路号码，写入 endpoint.callerid")
    private String lineNumber;

    @Schema(description = "认证账号，账号认证方式必填")
    private String authUsername;

    /**
     * 密码只接收不回显，避免管理端列表和详情把线路密码带出去
     */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @Schema(description = "认证密码，账号认证方式必填；编辑时留空表示不修改")
    private String authPassword;

    @Schema(description = "出局 From 用户")
    private String fromUser;

    @Schema(description = "出局 From 域")
    private String fromDomain;

    @Schema(description = "被叫号码前缀")
    private String prefix;

    @Schema(description = "外地号码是否补 0")
    private Boolean addZero;

    @Schema(description = "最大注册联系人数")
    private Integer maxContacts;

    @Schema(description = "外呼等待接听秒数")
    private Integer waitAnswerSeconds;

    @Schema(description = "描述")
    private String description;

    @Schema(description = "是否启用")
    private Boolean enabled;

    /**
     * 派生的 Asterisk 端点 ID，不落库
     */
    @Schema(description = "Asterisk 端点 ID")
    public String getEndpoint() {
        return TrunkEndpoint.of(id);
    }
}
