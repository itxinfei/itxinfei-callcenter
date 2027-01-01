package com.itxinfei.callcenter.aster.pojo.vo.seat;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 坐席分页查询条件
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class SeatQueryVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "工号，模糊匹配")
    private String seatNo;

    @Schema(description = "姓名，模糊匹配")
    private String name;

    @Schema(description = "状态：0 离线、1 空闲、2 通话中、3 小休、4 话后处理")
    private Integer status;

    @Schema(description = "坐席类型：1 人工、2 手机、3 网页")
    private Integer seatType;

    @Schema(description = "是否启用")
    private Boolean enabled;

    @Schema(description = "只看在线坐席（状态非离线）")
    private Boolean onlineOnly;
}
