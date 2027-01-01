package com.itxinfei.callcenter.aster.pojo.vo.seat;

import com.itxinfei.callcenter.aster.constants.SeatStatusEnum;
import com.itxinfei.callcenter.aster.constants.SeatTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 坐席出参（分页、详情共用）。
 *
 * <p>DEC-17：{@code /seat/page}、{@code /seat/{id}} 原来直接返回 {@code CallSeatDO}，
 * 基类内部字段（租户、创建人、更新人、删除时间等）一并外泄；本 VO 只保留页面要用的字段。</p>
 *
 * <p>{@code seatType}/{@code status} 在实体里就是枚举且带 {@code @JsonValue}，这里照抄类型，
 * 对外仍是数字口径。{@code registered} 是 {@code @Column(ignore = true)} 的计算字段（来自 Asterisk
 * ps_contacts），不属于基类内部口径，看板上必须与 {@code status} 分开呈现，故保留。
 * 分机号、端点 ID 是运营配置数据，不是凭据；分机注册密码另有专门接口按「本人明文 / 他人掩码」下发，不在本 VO。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "坐席")
public class SeatVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    private Long id;

    @Schema(description = "工号，全局唯一")
    private String seatNo;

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

    @Schema(description = "分机设备注册状态：true 已注册在线，false 未注册")
    private Boolean registered;

    @Schema(description = "最大并发通话数")
    private Integer maxConcurrent;

    @Schema(description = "所属组织")
    private Long orgId;

    @Schema(description = "绑定的系统用户ID")
    private Long userId;

    @Schema(description = "是否启用")
    private Boolean enabled;
}
