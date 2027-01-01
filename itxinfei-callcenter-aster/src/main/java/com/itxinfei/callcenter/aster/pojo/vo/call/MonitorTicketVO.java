package com.itxinfei.callcenter.aster.pojo.vo.call;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Date;

/**
 * 监听票据视图：一次申请只回一张票，拿着它去调监听接口。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "监听票据")
public class MonitorTicketVO {

    @Schema(description = "票据码，使用监听接口时必传")
    private String code;

    @Schema(description = "目标通话ID")
    private String callId;

    @Schema(description = "listen/whisper/barge")
    private String mode;

    @Schema(description = "主管坐席ID")
    private Long supervisorSeat;

    @Schema(description = "过期时间")
    private Date expireTime;
}
