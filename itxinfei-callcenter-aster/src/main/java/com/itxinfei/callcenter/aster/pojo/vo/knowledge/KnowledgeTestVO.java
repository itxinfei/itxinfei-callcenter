package com.itxinfei.callcenter.aster.pojo.vo.knowledge;

import com.itxinfei.callcenter.aster.realtime.knowledge.retriever.KbChunk;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 知识库检索试搜结果
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "知识库检索试搜结果")
public class KnowledgeTestVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "知识库来源值：0=系统 1=MaxKB 99=自定义")
    private Integer source;

    @Schema(description = "知识库来源名称")
    private String sourceName;

    @Schema(description = "检索方式")
    private String searchMode;

    @Schema(description = "实际使用的相似度阈值")
    private Double threshold;

    @Schema(description = "命中片段")
    private List<KbChunk> chunks;

    @Schema(description = "最高分")
    private Double bestScore;

    @Schema(description = "是否达到阈值判定命中")
    private Boolean hit;

    @Schema(description = "耗时（毫秒）")
    private Long elapsedMs;

    @Schema(description = "检索失败原因；成功时为空")
    private String error;

    @Schema(description = "补充说明，例如系统来源未接入")
    private String note;
}
