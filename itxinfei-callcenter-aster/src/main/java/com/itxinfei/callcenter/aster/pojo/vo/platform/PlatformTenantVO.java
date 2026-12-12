package com.itxinfei.callcenter.aster.pojo.vo.platform;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Date;

/**
 * 平台租户概览与配额用量。
 */
@Data
public class PlatformTenantVO {

    @Schema(description = "租户主键")
    private Long id;

    @Schema(description = "租户编码")
    private String tenantCode;

    @Schema(description = "租户名称")
    private String tenantName;

    @Schema(description = "域名")
    private String domain;

    @Schema(description = "联系人")
    private String contactName;

    @Schema(description = "联系电话")
    private String contactPhone;

    @Schema(description = "联系地址")
    private String address;

    @Schema(description = "账号额度，-1 表示不限")
    private Integer accountNumber;

    @Schema(description = "过期时间")
    private Date expireTime;

    @Schema(description = "启用状态：1 启用，0 停用")
    private Integer enabled;

    @Schema(description = "创建时间")
    private Date createTime;

    @Schema(description = "已建坐席数")
    private Long seatCount;

    @Schema(description = "已建技能组数")
    private Long skillCount;

    @Schema(description = "已建 DID 数")
    private Long didCount;

    @Schema(description = "已建中继数")
    private Long trunkCount;

    @Schema(description = "当前请求是否为平台租户")
    private Boolean platform;

    @Schema(description = "当前请求的租户来源")
    private String source;
}
