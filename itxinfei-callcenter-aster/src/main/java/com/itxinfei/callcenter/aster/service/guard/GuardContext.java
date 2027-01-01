package com.itxinfei.callcenter.aster.service.guard;

import lombok.Builder;
import lombok.Data;

/**
 * 外呼守卫判定上下文：一次「要不要放行这通电话」所需的全部输入。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Builder(toBuilder = true)
public class GuardContext {

    /** 场景：manual 坐席手动外呼 / predictive 预测外呼 */
    private String scene;

    /** 租户编码；为空时按系统默认租户处理（调度线程无登录上下文） */
    private String tenantCode;

    /** 被叫号码（原始写法，判定前统一归一化） */
    private String phone;

    /** 操作人：手动=坐席ID，预测=任务创建人 */
    private Long operator;

    /** 预测外呼任务ID */
    private Long taskId;

    public static final String SCENE_MANUAL = "manual";
    public static final String SCENE_PREDICTIVE = "predictive";
}
