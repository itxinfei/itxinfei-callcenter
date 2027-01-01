package com.itxinfei.callcenter.aster.pojo.vo.outbound;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

import java.util.Map;

/**
 * 预约回拨建号入参。
 *
 * <p>业务场景是客户在通话里说「下午再打给我」：坐席挂断后把这个号码连同约定时间
 * 丢进某个外呼任务，到点由调度器自动呼出，避免靠人脑记。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class OutboundCallbackPhoneVO {

    @Schema(description = "客户号码，5-11 位数字，可带 +86")
    @NotBlank(message = "客户号码不能为空")
    @Pattern(regexp = "^\\+?\\d{5,11}$", message = "客户号码格式不正确")
    private String phone;

    @Schema(description = "预约拨打时间，yyyy-MM-dd HH:mm；必须晚于当前时间")
    private String nextCallTime;

    @Schema(description = "机器人参数，可空")
    private Map<String, Object> params;
}
