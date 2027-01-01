package com.itxinfei.callcenter.aster.dbs.entity.intercept;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import com.itxinfei.callcenter.aster.constants.InterceptRuleEnum;
import com.itxinfei.callcenter.platform.dbs.entity.TenantEntity;

/**
 * 外呼拦截记录（C1/C2/B3/N2 共用证据表）
 * <p>只增不改：不放 updateUser/updateTime 的语义依赖，写入由 InsertFieldsListener 填充创建列。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_intercept_log")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class CallInterceptLogDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "主键")
    private Long id;

    @Schema(description = "场景 manual:坐席手动外呼 predictive:预测外呼")
    private String scene;

    @Schema(description = "被叫号码（掩码后入库，口径同 CDR 导出）")
    private String phone;

    @Schema(description = "规则类型")
    private InterceptRuleEnum ruleType;

    @Schema(description = "命中层级 GLOBAL/TENANT/OVERRIDE")
    private String ruleLevel;

    @Schema(description = "判定结果 0:拦截 1:放行")
    private Boolean allowed;

    @Schema(description = "判定说明")
    private String reason;

    @Schema(description = "操作人（手动=坐席ID，预测=任务创建人）")
    private Long operator;

    @Schema(description = "预测外呼任务ID")
    private Long taskId;
}
