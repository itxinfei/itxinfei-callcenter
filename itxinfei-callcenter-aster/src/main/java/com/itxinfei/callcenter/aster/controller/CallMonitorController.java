package com.itxinfei.callcenter.aster.controller;

import com.itxinfei.callcenter.aster.pojo.vo.monitor.RealtimeMonitorVO;
import com.itxinfei.callcenter.aster.pojo.vo.monitor.WallboardVO;
import com.itxinfei.callcenter.aster.service.ICallMonitorService;
import com.itxinfei.callcenter.aster.service.support.CallWallboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import jakarta.servlet.http.HttpServletRequest;
import com.itxinfei.callcenter.platform.controller.BaseController;
import com.itxinfei.callcenter.platform.rsp.R;

/**
 * 主管实时监控。
 * <p>类名带 Call 前缀，避免与其他监控控制器同名导致的默认 Bean 名冲突。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Tag(name = "实时监控")
@Validated
@RestController
@RequestMapping("/monitor")
@RequiredArgsConstructor
public class CallMonitorController extends BaseController {

    private final ICallMonitorService callMonitorService;
    private final CallWallboardService callWallboardService;

    @Operation(summary = "强制挂断 AI 会话", description = "按通道名找到进程内在途实时会话并立即挂断；会话不存在时返回 false")
    @PostMapping("/session/hangup")
    public R<Boolean> hangupSession(@Parameter(description = "Asterisk 通道名", required = true)
                                    @RequestParam("channel") String channel) {
        // 用 R.data 而非 R.status：后者把 false 映射成系统码 505「操作失败」，
        // 与注释约定的「会话不存在时返回 false」不符，前端按 data===false 判定会落空
        return R.data(callMonitorService.hangupSession(channel));
    }

    @Operation(summary = "实时快照", description = "坐席/队列状态 + 进程内 AI 实时会话；只读快照，前端 10-20 秒轮询")
    @GetMapping("/realtime")
    public R<RealtimeMonitorVO> realtime(HttpServletRequest request) {
        // 带内部标记的请求只回本机快照，供其他实例聚合时避免递归
        boolean internal = "1".equals(request.getHeader("X-Internal-Request"));
        return R.data(callMonitorService.realtime(internal));
    }

    @Operation(summary = "实时大屏快照", description = "坐席状态墙 + 技能组队列 + 今日排队/接通指标；只读，前端 15 秒轮询")
    @GetMapping("/wallboard")
    public R<WallboardVO> wallboard() {
        return R.data(callWallboardService.board());
    }
}
