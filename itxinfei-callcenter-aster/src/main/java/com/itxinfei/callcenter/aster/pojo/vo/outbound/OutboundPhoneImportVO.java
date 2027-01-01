package com.itxinfei.callcenter.aster.pojo.vo.outbound;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.Map;

/**
 * 号码导入。号码支持换行、逗号、分号混排；
 * params 为整批共享的机器人参数，写入每条号码的 call_params。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class OutboundPhoneImportVO {

    @Schema(description = "号码文本，换行/逗号/分号分隔")
    @NotBlank(message = "号码文本不能为空")
    private String phones;

    @Schema(description = "整批共享的机器人参数")
    private Map<String, Object> params;

    @Schema(description = "整批共享的预约拨打时间 yyyy-MM-dd HH:mm；必须晚于当前时间，留空表示随时可拨")
    private String nextCallTime;
}
