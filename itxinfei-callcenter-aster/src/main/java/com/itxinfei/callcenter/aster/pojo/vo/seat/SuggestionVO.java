package com.itxinfei.callcenter.aster.pojo.vo.seat;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 坐席助手推荐话术：按客户这句话从智能体知识库召回的片段。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Accessors(chain = true)
public class SuggestionVO {

    @Schema(description = "知识库名称")
    private String kbName;

    @Schema(description = "片段标题")
    private String title;

    @Schema(description = "推荐内容")
    private String content;

    @Schema(description = "相似度得分（来源未提供时为空）")
    private Double score;
}
