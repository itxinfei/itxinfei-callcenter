package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.aster.constants.SeatStatusEnum;
import com.itxinfei.callcenter.aster.constants.SeatTypeEnum;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.QueueMembersDao;
import com.itxinfei.callcenter.aster.dbs.entity.seat.CallSeatDO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.List;

/**
 * 坐席状态与队列成员可用性联动。
 *
 * <p>解决的缺口：{@code queue_members.paused} 原来是配置时一次写死 false，
 * 之后签入、签出、小休、话后处理都不动它。结果是坐席签出或小休了，
 * 队列照样把客户派到他的分机 —— 人不在，电话白打，客户白等。</p>
 *
 * <p>口径：<b>只有空闲（IDLE）的坐席可接队列来电</b>。离线、小休、话后处理一律暂停。
 * 通话中（BUSY）不在这里置暂停 —— 队列成员的 {@code ringinuse=no} 已经会跳过设备占用的成员，
 * 而且通话事件万一漏了，靠 device state 兜底也不会把坐席永久卡在暂停里。</p>
 *
 * <p>生效方式：直接改 realtime 表 {@code queue_members}。实测 Asterisk 实时读表
 * （改库后 {@code queue show} 立刻显示 paused），不需要 AMI 也不需要 reload。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SeatQueueAvailability {

    private final QueueMembersDao queueMembersDao;
    private final PhysicalNameResolver physicalNameResolver;

    /** 该状态能不能接队列来电 */
    public boolean acceptable(SeatStatusEnum status) {
        return status == SeatStatusEnum.IDLE;
    }

    /**
     * 按坐席当前状态同步队列暂停标记。
     * <p>调用方负责先把 {@code seat.status} 改好再调这里；没挂分机的坐席直接跳过。</p>
     */
    public void sync(CallSeatDO seat) {
        if (seat == null) {
            return;
        }
        String memberInterface = memberInterface(seat);
        if (memberInterface == null) {
            return;
        }
        boolean paused = !acceptable(seat.getStatus());
        try {
            boolean changed = queueMembersDao.setPausedByInterfaces(paused, List.of(memberInterface));
            if (changed) {
                log.info("[SeatQueue] 坐席 {}（分机 {}）队列可用性同步==>>interface={}, paused={}",
                        seat.getSeatNo(), seat.getExtension(), memberInterface, paused);
            }
        } catch (Exception exception) {
            // 队列联动失败不能让签入/签出这类主流程回滚
            log.warn("[SeatQueue] 同步坐席 {} 队列可用性失败: {}", seat.getSeatNo(), exception.getMessage());
        }
    }

    /**
     * 坐席在 queue_members 里的成员接口，与 {@code CallSkillGroupServiceImpl#resync} 保持同一规则：
     * {@code PJSIP/<物理端点ID>}，网页坐席额外加 {@code web} 后缀（网页坐席没有物理话机）。
     *
     * @return 没绑分机的坐席返回 null
     */
    public String memberInterface(CallSeatDO seat) {
        String endpointId = endpointId(seat);
        return endpointId == null ? null : "PJSIP/" + endpointId;
    }

    /**
     * 坐席在 Asterisk 上的物理端点名，与 {@code CallSkillGroupServiceImpl#resync} 同一规则：
     * 网页坐席加 {@code web} 后缀（没有物理话机）。
     */
    public String endpointId(CallSeatDO seat) {
        if (seat == null || Fc.isBlank(seat.getExtension())) {
            return null;
        }
        String endpointId = Fc.isBlank(seat.getEndpointId())
                ? physicalNameResolver.endpointId(seat.getExtension(), seat.getTenantCode())
                : seat.getEndpointId();
        if (SeatTypeEnum.WEB == seat.getSeatType()) {
            endpointId = endpointId + "web";
        }
        return endpointId;
    }
}
