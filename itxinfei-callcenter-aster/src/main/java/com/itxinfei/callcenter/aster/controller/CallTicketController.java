package com.itxinfei.callcenter.aster.controller;

import com.itxinfei.callcenter.aster.dbs.entity.ticket.CallTicketDO;
import com.itxinfei.callcenter.aster.pojo.vo.ticket.TicketDetailVO;
import com.itxinfei.callcenter.aster.pojo.vo.ticket.TicketQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.ticket.TicketVO;
import com.itxinfei.callcenter.aster.service.support.CallTicketService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.itxinfei.callcenter.platform.auth.utils.ShieldUtil;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.platform.util.Fc;

/**
 * 轻量工单接口。
 *
 * <p>操作人一律取登录态（{@link ShieldUtil#getUserId()}），不再接受请求参数：
 * 否则任意登录用户可伪造 {@code creator/createUser/updateUser} 与流转日志的操作人。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Tag(name = "工单")
@RestController
@RequestMapping("/ticket")
@RequiredArgsConstructor
public class CallTicketController {

    private final CallTicketService ticketService;

    @Operation(summary = "建单")
    @PostMapping("/create")
    public R<TicketVO> create(@Validated @RequestBody CallTicketDO form) {
        return R.data(ticketService.create(form, currentOperator()));
    }

    @Operation(summary = "从坐席在途通话建单")
    @PostMapping("/create-from-seat")
    public R<TicketVO> createFromSeat(@RequestParam Long seatId,
                                          @RequestParam(required = false) String title) {
        return R.data(ticketService.createFromSeat(seatId, title, currentOperator()));
    }

    @Operation(summary = "派单")
    @PostMapping("/assign")
    public R<Boolean> assign(@RequestParam Long id,
                             @RequestParam Long assignee) {
        return R.status(ticketService.assign(id, assignee, currentOperator()));
    }

    @Operation(summary = "派给处理组")
    @PostMapping("/assign-group")
    public R<Boolean> assignGroup(@RequestParam Long id,
                                  @RequestParam Long groupId) {
        return R.status(ticketService.assignGroup(id, groupId, currentOperator()));
    }

    @Operation(summary = "登记处理")
    @PostMapping("/handle")
    public R<Boolean> handle(@RequestParam Long id,
                             @RequestParam(required = false) String remark) {
        return R.status(ticketService.handle(id, remark, currentOperator()));
    }

    @Operation(summary = "关闭工单")
    @PostMapping("/close")
    public R<Boolean> close(@RequestParam Long id,
                            @RequestParam String remark) {
        return R.status(ticketService.close(id, remark, currentOperator()));
    }

    @Operation(summary = "作废工单")
    @PostMapping("/cancel")
    public R<Boolean> cancel(@RequestParam Long id,
                             @RequestParam(required = false) String remark) {
        return R.status(ticketService.cancel(id, remark, currentOperator()));
    }

    @Operation(summary = "工单分页")
    @GetMapping("/page")
    public R<Pg<TicketVO>> page(TicketQueryVO query) {
        return R.data(ticketService.page(query));
    }

    @Operation(summary = "工单详情含流转记录")
    @GetMapping("/detail")
    public R<TicketDetailVO> detail(@RequestParam Long id) {
        return R.data(ticketService.detail(id));
    }

    /**
     * 当前登录用户 ID；未登录直接拒绝，避免操作人落空或被参数伪造。
     */
    private Long currentOperator() {
        Long userId = ShieldUtil.getUserId();
        // D-T12-02：登录态缺失统一 CallcenterError.Auth（401），与 PlatformTenantServiceImpl 同口径
        CallcenterAssert.notNull(userId, CallcenterError.Auth, "用户未登录");
        return userId;
    }
}
