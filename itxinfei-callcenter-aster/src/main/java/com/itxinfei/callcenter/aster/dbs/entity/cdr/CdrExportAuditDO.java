package com.itxinfei.callcenter.aster.dbs.entity.cdr;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import com.itxinfei.callcenter.platform.dbs.entity.TenantEntity;

/**
 * CDR 导出审计（C4）：每次导出落一行，谁、什么条件、多少行、是否明文号码。
 *
 * <p>只增不改：保留证据链，不做逻辑删除之外的更新语义；创建列由 InsertFieldsListener 填充。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "cdr_export_audit")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class CdrExportAuditDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "主键")
    private Long id;

    @Schema(description = "导出人用户ID")
    private Long userId;

    @Schema(description = "导出人姓名")
    private String userName;

    @Schema(description = "筛选条件摘要（号码按掩码口径记录）")
    private String querySummary;

    @Schema(description = "导出行数")
    private Integer rowCount;

    @Schema(description = "是否含明文号码 0:脱敏 1:明文")
    private Boolean plain;
}
