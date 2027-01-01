package com.itxinfei.callcenter.aster.dbs.entity.dnc;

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

import java.time.LocalDateTime;

/**
 * DNC 人工覆盖（C2）
 * <p>判定优先级高于全局名单与租户名单：allow 单次放行 / block 单次拉黑。
 * effect=single 命中后由服务删除该行，回到「按全局/租户名单重新判定」的口径。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_dnc_override")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class CallDncOverrideDO extends TenantEntity {

    /** 模式：放行（优先于名单） */
    public static final String MODE_ALLOW = "allow";

    /** 模式：拉黑（优先于名单） */
    public static final String MODE_BLOCK = "block";

    /** 效力：单次，命中即消费 */
    public static final String EFFECT_SINGLE = "single";

    /** 效力：当日有效 */
    public static final String EFFECT_DAY = "day";

    /** 效力：永久 */
    public static final String EFFECT_PERMANENT = "permanent";

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "主键")
    private Long id;

    @Schema(description = "号码（统一为纯数字存储）")
    @NotBlank(message = "号码不能为空")
    private String phone;

    @Schema(description = "模式 allow:放行 block:拉黑")
    @NotBlank(message = "模式不能为空")
    private String mode;

    @Schema(description = "效力 single:单次 day:当日 permanent:永久")
    @NotBlank(message = "效力不能为空")
    private String effect;

    @Schema(description = "失效时间；single 命中即删，day 为当日 23:59:59，permanent 为 NULL")
    private LocalDateTime expireTime;
}
