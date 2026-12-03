package com.itxinfei.xfhj.aster.pojo.vo.cdr;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 坐席工时行：按区间聚合的状态段时长。
 *
 * <p>口径：在线 = 非离线状态累计；通话 = 状态2；示忙 = 小休+话后处理（状态3/4）；
 * 空闲 = 状态1；占用率 =（通话 + 示忙）/ 在线。整天离线的坐席不出现在结果里。</p>
 *
 * @author 心飞
 */
@Data
@Schema(description = "坐席工时行")
public class SeatWorktimeVO {

    @Schema(description = "坐席ID")
    private Long seatId;

    @Schema(description = "工号")
    private String seatNo;

    @Schema(description = "姓名")
    private String name;

    @Schema(description = "分机号")
    private String extension;

    @Schema(description = "在线时长（秒），离线段不计入")
    private long onlineSeconds;

    @Schema(description = "通话时长（秒）")
    private long talkSeconds;

    @Schema(description = "示忙时长（秒），小休 + 话后处理")
    private long busySeconds;

    @Schema(description = "空闲时长（秒）")
    private long idleSeconds;

    @Schema(description = "占用率（%），(通话 + 示忙) / 在线，在线为 0 时为 0")
    private double occupancyRate;
}
