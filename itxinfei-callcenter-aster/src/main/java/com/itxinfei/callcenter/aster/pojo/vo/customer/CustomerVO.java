package com.itxinfei.callcenter.aster.pojo.vo.customer;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 客户档案出参。号码只给脱敏值。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "客户档案")
public class CustomerVO {

    @Schema(description = "主键")
    private Long id;

    @Schema(description = "脱敏号码")
    private String maskedPhone;

    @Schema(description = "客户姓名")
    private String name;

    @Schema(description = "所属公司")
    private String company;

    @Schema(description = "标签，逗号分隔")
    private String tags;

    @Schema(description = "等级：1 普通 2 重点 3 VIP")
    private Integer level;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;

    @Schema(description = "来源：1 手动建档 2 接通自动建档")
    private Integer source;

    @Schema(description = "累计通话次数（含未接通）")
    private Integer totalCalls;

    @Schema(description = "接通次数")
    private Integer connectedCalls;

    @Schema(description = "最近一次通话时间")
    private LocalDateTime lastCallTime;
}
