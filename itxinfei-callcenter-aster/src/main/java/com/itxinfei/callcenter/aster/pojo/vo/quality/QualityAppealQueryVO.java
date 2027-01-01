package com.itxinfei.callcenter.aster.pojo.vo.quality;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 质检申诉分页查询条件
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "质检申诉查询")
public class QualityAppealQueryVO {

    @Schema(description = "状态：1 待处理，2 已通过，3 已驳回；不传查全部")
    private Integer status;

    @Schema(description = "开始时间 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss")
    private String beginTime;

    @Schema(description = "结束时间 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss")
    private String endTime;

    @Schema(description = "页码，从 1 开始")
    private Integer pageNum;

    @Schema(description = "每页条数，最大 100")
    private Integer pageSize;
}
