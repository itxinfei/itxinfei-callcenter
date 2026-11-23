package com.qidiangk.smart.aster.pojo.vo.seat;

import com.qidiangk.smart.aster.constants.SeatStatusEnum;
import com.qidiangk.smart.aster.constants.SeatTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 坐席分页查询条件
 *
 * @author 心飞
 */
@Data
public class SeatQueryVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "工号，模糊匹配")
    private String seatNo;

    @Schema(description = "姓名，模糊匹配")
    private String name;

    @Schema(description = "状态")
    private SeatStatusEnum status;

    @Schema(description = "坐席类型")
    private SeatTypeEnum seatType;

    @Schema(description = "是否启用")
    private Boolean enabled;
}
