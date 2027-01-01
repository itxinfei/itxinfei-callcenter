package com.itxinfei.callcenter.aster.pojo.vo.route;

import com.itxinfei.callcenter.aster.constants.CallRouteDirectionEnum;
import com.itxinfei.callcenter.aster.constants.CallRouteTargetEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 路由出参（分页、详情、匹配试算共用）。
 *
 * <p>DEC-17：{@code /route/page}、{@code /route/{id}}、{@code /route/match} 原来直接返回
 * {@code CallRouteDO}，基类内部字段（租户、创建人、更新人、删除时间等）一并外泄；本 VO 只保留页面要用的字段。</p>
 *
 * <p>{@code type}/{@code routeType} 在实体里就是枚举且带 {@code @JsonValue}，这里照抄类型，
 * 对外仍是数字口径，不因换 VO 而变成枚举名。路由号码与目标值是运营配置数据，不是凭据，不做掩码。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "路由")
public class RouteVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "路由ID")
    private Long id;

    @Schema(description = "路由名称")
    private String name;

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

    @Schema(description = "目标值：坐席ID/技能组ID/语音文件ID/中继名/SIP地址/IVR编码")
    private String routeValue;

    @Schema(description = "描述")
    private String description;

    @Schema(description = "是否启用")
    private Boolean enabled;
}
