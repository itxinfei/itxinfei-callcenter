package com.itxinfei.callcenter.aster.pojo.vo.platform;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 平台审计分页查询。
 */
@Data
public class PlatformAuditQueryVO {

    @Schema(description = "页码，从 1 开始")
    private Integer pageNum = 1;

    @Schema(description = "每页条数")
    private Integer pageSize = 20;

    @Schema(description = "目标租户")
    private String targetTenant;

    @Schema(description = "操作类型")
    private String action;

    public int offset() {
        int page = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int size = pageSize == null || pageSize < 1 ? 20 : Math.min(pageSize, 200);
        return (page - 1) * size;
    }

    public int limit() {
        return pageSize == null || pageSize < 1 ? 20 : Math.min(pageSize, 200);
    }
}
