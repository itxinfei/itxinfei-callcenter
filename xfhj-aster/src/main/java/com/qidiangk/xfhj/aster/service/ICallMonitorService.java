package com.qidiangk.xfhj.aster.service;

import com.qidiangk.xfhj.aster.pojo.vo.monitor.RealtimeMonitorVO;

/**
 * 主管实时监控 Service
 *
 * @author 心飞
 */
public interface ICallMonitorService {

    /** 当前租户的坐席/队列快照 + 进程内 AI 实时会话 */
    RealtimeMonitorVO realtime();

    /** 主管强制挂断指定通道上的 AI 实时会话；会话不存在时返回 false */
    boolean hangupSession(String channel);
}
