package com.itxinfei.callcenter.aster.pojo.vo.quality;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 质检汇总：按时间区间统计总量、等级分布、五项均分与质检人工作量。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "质检汇总")
public class QualitySummaryVO implements Serializable {

    @Schema(description = "质检总数")
    private long total;

    @Schema(description = "优秀数量（总分 90 及以上）")
    private long excellent;

    @Schema(description = "合格数量（总分 70-89）")
    private long qualified;

    @Schema(description = "待改进数量（总分 70 以下）")
    private long improve;

    @Schema(description = "平均总分，无数据为 0")
    private double avgScore;

    @Schema(description = "服务态度均分")
    private double avgService;

    @Schema(description = "业务准确均分")
    private double avgBusiness;

    @Schema(description = "沟通规范均分")
    private double avgStandard;

    @Schema(description = "情绪控制均分")
    private double avgEmotion;

    @Schema(description = "信息记录均分")
    private double avgRecord;

    @Schema(description = "质检人工作量，按质检条数倒序")
    private List<InspectorRow> inspectors = new ArrayList<>();

    @Data
    @Schema(description = "质检人工作量")
    public static class InspectorRow implements Serializable {

        @Schema(description = "质检人，未署名单列")
        private String inspector;

        @Schema(description = "质检条数")
        private long total;

        @Schema(description = "平均总分")
        private double avgScore;

        @Schema(description = "优秀条数")
        private long excellent;

        public InspectorRow(String inspector) {
            this.inspector = inspector;
        }
    }
}
