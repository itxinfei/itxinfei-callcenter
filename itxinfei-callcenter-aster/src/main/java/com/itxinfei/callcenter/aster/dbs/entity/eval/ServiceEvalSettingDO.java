package com.itxinfei.callcenter.aster.dbs.entity.eval;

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
 * 服务评价设置（租户级）。
 *
 * <p>评价形式做成配置而不是写死：五分制适合需要打散评分的场景，两键制适合只想知道满意不满意，
 * 关闭则整通电话结束直接挂机。改模式不动代码，改的是开关。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_satisfaction_setting")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class ServiceEvalSettingDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "主键")
    private Long id;

    @Schema(description = "评价模式：1 五分制 2 两键制 3 关闭")
    private Integer mode;

    @Schema(description = "提示音文件，Asterisk 可见路径且不带扩展名；为空则不播报也不收键")
    private String promptFile;

    @Schema(description = "等按键秒数")
    private Integer keyTimeoutSeconds;

    @Schema(description = "未按键重播次数")
    private Integer repeatTimes;

    @Schema(description = "是否再收一段语音留言")
    private Boolean allowComment;

    @Schema(description = "低分自动建单：1 开 0 关，默认关")
    private Integer autoTicketOnLow;

    @Schema(description = "是否启用")
    private Boolean enabled;
}
