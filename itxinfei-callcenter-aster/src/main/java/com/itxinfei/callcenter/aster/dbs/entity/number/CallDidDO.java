package com.itxinfei.callcenter.aster.dbs.entity.number;

import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import com.itxinfei.callcenter.platform.dbs.entity.TenantEntity;

/**
 * 呼入 DID 归属。
 * <p>
 * 一个 DID 全局只能归属一个租户、一个入站中继，是入站租户判定的唯一权威源。
 * {@code call_number} 继续用于外呼显号/号码池，不再承担入站归属。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_did")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class CallDidDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "DID ID")
    private Long id;

    @NotBlank(message = "DID 号码不能为空")
    @Schema(description = "DID 号码，全局唯一")
    private String phone;

    @Schema(description = "归属入站中继ID")
    private Long trunkId;

    @Schema(description = "绑定的呼入路由ID，为空时按号码匹配本租户 call_route")
    private Long routeId;

    @Schema(description = "说明")
    private String description;

    @Schema(description = "是否启用")
    private Boolean enabled;

    /**
     * 列表展示用，不落库
     */
    @Column(ignore = true)
    @Schema(description = "中继名称")
    private String trunkName;

    /**
     * 列表展示用，不落库
     */
    @Column(ignore = true)
    @Schema(description = "路由名称")
    private String routeName;
}
