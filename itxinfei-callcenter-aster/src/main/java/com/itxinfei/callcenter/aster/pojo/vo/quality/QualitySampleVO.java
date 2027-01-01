package com.itxinfei.callcenter.aster.pojo.vo.quality;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;

/**
 * 质检抽检任务出参（分页）。
 *
 * <p>DEC-17：{@code /quality/sample/page} 原来直接返回 {@code QualitySampleDO}；本 VO 只保留页面要用的字段。
 * {@code beginTime}/{@code endTime} 在实体里就是 {@link Date} 且无格式注解，这里照抄类型，
 * 避免换成 LocalDateTime 后对外序列化形态跟着变。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "质检抽检任务")
public class QualitySampleVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "任务ID")
    private Long id;

    @Schema(description = "任务名称")
    private String name;

    @Schema(description = "抽检比例 1-100（百分比）")
    private Integer ratio;

    @Schema(description = "抽检通话起始时间")
    private Date beginTime;

    @Schema(description = "抽检通话结束时间")
    private Date endTime;

    @Schema(description = "状态 0待执行 1已执行")
    private Integer status;

    @Schema(description = "抽取通话条数")
    private Integer totalCount;

    @Schema(description = "成功质检条数")
    private Integer successCount;

    @Schema(description = "备注")
    private String remark;
}
