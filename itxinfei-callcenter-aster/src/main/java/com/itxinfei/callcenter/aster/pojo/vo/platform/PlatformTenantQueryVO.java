package com.itxinfei.callcenter.aster.pojo.vo.platform;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 平台租户分页查询。
 */
@Data
public class PlatformTenantQueryVO {

    @Schema(description = "页码，从 1 开始")
    private Integer pageNum = 1;

    @Schema(description = "每页条数")
    private Integer pageSize = 20;

    @Schema(description = "租户编码，模糊匹配")
    private String tenantCode;

    @Schema(description = "租户名称，模糊匹配")
    private String tenantName;

    @Schema(description = "启用状态：1 启用，0 停用")
    private Integer enabled;

    public int offset() {
        int page = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int size = pageSize == null || pageSize < 1 ? 20 : Math.min(pageSize, 200);
        return (page - 1) * size;
    }

    public int limit() {
        return pageSize == null || pageSize < 1 ? 20 : Math.min(pageSize, 200);
    }
}
