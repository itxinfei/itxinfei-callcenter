package com.itxinfei.callcenter.aster.dbs.entity.seat;

import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import com.itxinfei.callcenter.aster.constants.SeatStatusEnum;
import com.itxinfei.callcenter.aster.constants.SeatTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import com.itxinfei.callcenter.platform.dbs.entity.TenantEntity;

/**
 * 人工坐席
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_seat")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class CallSeatDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "主键")
    private Long id;

    @NotBlank(message = "工号不能为空")
    @Schema(description = "工号，全局唯一")
    private String seatNo;

    @NotBlank(message = "姓名不能为空")
    @Schema(description = "姓名")
    private String name;

    @Schema(description = "租户内逻辑分机号，坐席和客户看到的是这个号")
    private String extension;

    @Schema(description = "Asterisk 物理端点 ID，由租户命名空间生成，非默认租户带 t{tenantCode}_ 前缀")
    private String endpointId;

    @Schema(description = "坐席类型 1:人工 2:手机坐席 3:网页坐席")
    private SeatTypeEnum seatType;

    @Schema(description = "状态 0:离线 1:空闲 2:通话中 3:小休 4:话后处理")
    private SeatStatusEnum status;

    /**
     * 分机设备的真实注册状态，来自 Asterisk ps_contacts，只读展示，不落库。
     * <p>和 {@link #status} 是两个概念：status 是坐席签入（人是否在岗），
     * registered 是话机是否真的注册在 Asterisk 上。设备没注册时电话打不到人，
     * 但坐席可能仍然显示空闲，看板必须把两者分开呈现。</p>
     */
    @Column(ignore = true)
    @Schema(description = "分机设备注册状态：true 已注册在线，false 未注册")
    private Boolean registered;

    @Schema(description = "最大并发通话数")
    private Integer maxConcurrent;

    @Schema(description = "所属组织")
    private Long orgId;

    /**
     * 绑定的系统用户。坐席本身只管分机和状态，用户是登录后台的人；
     * 工单"派给组"后要靠这层关系判断认领的人是否真在组里。
     */
    @Schema(description = "绑定的系统用户ID")
    private Long userId;

    @Schema(description = "是否启用")
    private Boolean enabled;
}
