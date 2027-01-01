package com.itxinfei.callcenter.aster.pojo.vo.skill;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Map;

/**
 * 技能试跑入参：用一组样例会话数据模拟触发条件
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "技能试跑入参")
public class SkillSimulateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "模拟用户说的话")
    private String userText;

    @Schema(description = "模拟 AI 上一轮回复（关键词规则识别 AI 时用）")
    private String botText;

    @Schema(description = "模拟当前轮次，从 1 开始，默认 1")
    @Min(value = 1, message = "轮次从 1 开始")
    private Integer turnSeq;

    @Schema(description = "模拟已通话分钟数，默认 0")
    @Min(value = 0, message = "通话时长不能为负")
    @Max(value = 1440, message = "模拟通话时长不能超过 1440 分钟")
    private Integer durationMinutes;

    @Schema(description = "模拟会话变量，键为变量名、值为变量值")
    private Map<String, Object> variables;
}
