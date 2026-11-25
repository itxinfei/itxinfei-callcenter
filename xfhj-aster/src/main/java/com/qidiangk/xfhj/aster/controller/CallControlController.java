package com.qidiangk.xfhj.aster.controller;

import com.qidiangk.xfhj.aster.pojo.dto.CallControlOriginateDTO;
import com.qidiangk.xfhj.aster.pojo.dto.CallControlTransferDTO;
import com.qidiangk.xfhj.aster.pojo.vo.call.CallControlCallVO;
import com.qidiangk.xfhj.aster.pojo.vo.call.CallControlEventPageVO;
import com.qidiangk.xfhj.aster.service.ICallControlService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import top.jpower.core.boot.controller.BaseController;
import top.jpower.core.util.rsp.R;

import java.util.List;

/**
 * 呼叫控制。
 * <p>
 * 供业务系统/CRM 点击外呼：先振铃坐席，坐席接听后自动拨叫目标并桥接。
 *
 * @author 心飞
 */
@Tag(name = "呼叫控制")
@Validated
@RestController
@RequestMapping("/call-control")
@RequiredArgsConstructor
public class CallControlController extends BaseController {

    private final ICallControlService callControlService;

    @Operation(summary = "点击外呼", description = "先振铃坐席终端，坐席接听后拨叫 target；返回 callId 用于挂断和事件关联")
    @PostMapping("/originate")
    public R<CallControlCallVO> originate(@Valid @RequestBody CallControlOriginateDTO request) {
        return R.data(callControlService.originate(request));
    }

    @Operation(summary = "挂断", description = "按 callId 挂断坐席与被叫两路；服务端会话丢失时可用 channel 直接挂断")
    @PostMapping("/{callId}/hangup")
    public R<CallControlCallVO> hangup(@Parameter(description = "呼叫ID") @PathVariable("callId") @NotNull String callId,
                                       @Parameter(description = "可选，直接指定 Asterisk 通道名")
                                       @RequestParam(value = "channel", required = false) String channel) {
        return R.data(callControlService.hangup(callId, channel));
    }

    @Operation(summary = "盲转", description = "把被叫腿重定向到 target，并挂断坐席腿；仅已接通的通话可转接")
    @PostMapping("/{callId}/transfer")
    public R<CallControlCallVO> transfer(
            @Parameter(description = "呼叫ID") @PathVariable("callId") @NotNull String callId,
            @Valid @RequestBody CallControlTransferDTO request) {
        return R.data(callControlService.transfer(callId, request));
    }

    @Operation(summary = "活动通话", description = "默认只返回未结束会话；includeEnded=true 返回保留的最近会话")
    @GetMapping("/calls")
    public R<List<CallControlCallVO>> calls(
            @Parameter(description = "是否包含已结束会话")
            @RequestParam(value = "includeEnded", defaultValue = "false") boolean includeEnded) {
        return R.data(callControlService.calls(includeEnded));
    }

    @Operation(summary = "通话详情")
    @GetMapping("/calls/{callId}")
    public R<CallControlCallVO> call(@Parameter(description = "呼叫ID") @PathVariable("callId") @NotNull String callId) {
        return R.data(callControlService.call(callId));
    }

    @Operation(summary = "AMI 事件增量", description = "客户端按 afterId 轮询；首次传 0，返回 lastId 作为下一次 afterId")
    @GetMapping("/events")
    public R<CallControlEventPageVO> events(
            @Parameter(description = "上次返回的 lastId")
            @RequestParam(value = "afterId", defaultValue = "0") long afterId,
            @Parameter(description = "本页最多返回条数，1-200")
            @RequestParam(value = "limit", defaultValue = "50") int limit) {
        return R.data(callControlService.events(afterId, limit));
    }
}
