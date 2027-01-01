package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.pojo.vo.monitor.RealtimeMonitorVO;

/**
 * 主管实时监控 Service
 *
 * @author itxinfei（心飞为你飞）
 */
public interface ICallMonitorService {

    /** 当前租户的坐席/队列快照 + 本实例 AI 实时会话（internal=true，供其他实例聚合调用） */
    RealtimeMonitorVO realtime(boolean internal);

    /** 对外快照：本实例会话 + 其他存活实例的会话聚合 */
    default RealtimeMonitorVO realtime() {
        return realtime(false);
    }

    /** 主管强制挂断指定通道上的 AI 实时会话；会话不存在时返回 false */
    boolean hangupSession(String channel);
}
