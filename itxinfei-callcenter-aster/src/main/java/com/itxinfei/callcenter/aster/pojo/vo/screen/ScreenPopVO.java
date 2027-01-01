package com.itxinfei.callcenter.aster.pojo.vo.screen;

import com.itxinfei.callcenter.aster.pojo.vo.customer.CustomerVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Date;
import java.util.List;

/**
 * 来电弹屏数据。
 *
 * <p>只给坐席当下要用的信息：这是谁、打过几次、接通过几次、最近几通聊了多久、上一通什么时候。
 * 号码一律脱敏，全号不在这张卡片上出现。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "来电弹屏")
public class ScreenPopVO {

    @Schema(description = "坐席ID")
    private Long seatId;

    @Schema(description = "坐席姓名")
    private String seatName;

    @Schema(description = "坐席分机")
    private String extension;

    @Schema(description = "脱敏后的客户号码")
    private String maskedPhone;

    @Schema(description = "本次来电时间")
    private Date callTime;

    @Schema(description = "本次来电状态：响铃/接听/通话保持")
    private String callState;

    @Schema(description = "该号码历史通话总数")
    private Integer totalCalls;

    @Schema(description = "该号码历史接通数")
    private Integer connectedCalls;

    @Schema(description = "接听率百分比")
    private Double connectRate;

    @Schema(description = "最近一次来电时间")
    private Date lastCallTime;

    @Schema(description = "最近通话记录")
    private List<Recent> recent;

    @Schema(description = "客户档案，陌生号码为 null")
    private CustomerVO customer;

    /**
     * 最近一条通话摘要
     */
    @Data
    @Schema(description = "最近通话摘要")
    public static class Recent {

        @Schema(description = "通话时间")
        private Date callTime;

        @Schema(description = "接听分机")
        private String extension;

        @Schema(description = "通话状态")
        private String state;

        @Schema(description = "通话时长秒数，未接通为 0")
        private Integer durationSeconds;
    }
}
