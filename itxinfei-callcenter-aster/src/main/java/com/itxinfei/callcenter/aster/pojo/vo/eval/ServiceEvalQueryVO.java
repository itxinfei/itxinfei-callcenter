package com.itxinfei.callcenter.aster.pojo.vo.eval;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 服务评价明细查询条件
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "服务评价明细查询条件")
public class ServiceEvalQueryVO {

    @Schema(description = "客户号码，模糊匹配")
    private String phone;

    @Schema(description = "接听分机或队列名，模糊匹配")
    private String extension;

    @Schema(description = "分值下限（含），1-5")
    private Integer scoreMin;

    @Schema(description = "分值上限（含），1-5")
    private Integer scoreMax;

    @Schema(description = "是否已评价：true 只看打了分的，false 只看没打分的，不传不过滤")
    private Boolean evaluated;

    @Schema(description = "开始时间，支持 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss")
    private String beginTime;

    @Schema(description = "结束时间，支持 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss")
    private String endTime;
}
