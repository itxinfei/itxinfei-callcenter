package com.itxinfei.callcenter.aster.dbs.entity.route;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import com.itxinfei.callcenter.aster.constants.CallRouteDirectionEnum;
import com.itxinfei.callcenter.aster.constants.CallRouteTargetEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import com.itxinfei.callcenter.platform.dbs.entity.TenantEntity;

/**
 * 号码路由
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_route")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class CallRouteDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "路由ID")
    private Long id;

    @NotBlank(message = "路由名称不能为空")
    @Schema(description = "路由名称")
    private String name;

    @NotBlank(message = "路由号码不能为空")
    @Schema(description = "路由号码，支持正则，如 010.* / 138[0-9]{8}")
    private String routeNum;

    @Schema(description = "路由方向 1:呼入 2:呼出")
    private CallRouteDirectionEnum type;

    @Schema(description = "优先级 0-10，越大越先匹配")
    private Integer level;

    @Schema(description = "生效日程ID，为空表示不限时间")
    private Long scheduleId;

    @Schema(description = "目标类型 1:坐席 2:外呼 3:SIP 4:技能组 5:放音 6:IVR")
    private CallRouteTargetEnum routeType;

    @NotBlank(message = "路由目标值不能为空")
    @Schema(description = "目标值：坐席ID/技能组ID/语音文件ID/中继名/SIP地址/IVR编码")
    private String routeValue;

    @Schema(description = "描述")
    private String description;

    @Schema(description = "是否启用")
    private Boolean enabled;
}
