package com.itxinfei.callcenter.aster.pojo.vo.knowledge;

import com.itxinfei.callcenter.aster.constants.KbTriggerTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 知识库分页条件
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "知识库查询条件")
public class KnowledgeQueryVO {

    @Schema(description = "所属智能体ID")
    private Long agentId;

    @Schema(description = "知识库名称，模糊匹配")
    private String name;

    @Schema(description = "来源：0 系统、1 MaxKB、99 自定义")
    private Integer source;

    @Schema(description = "触发通道：interceptor 拦截器门控、function 工具调用")
    private KbTriggerTypeEnum triggerType;

    @Schema(description = "是否启用")
    private Boolean enabled;
}
