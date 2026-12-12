package com.itxinfei.callcenter.aster.controller;

import com.itxinfei.callcenter.aster.dbs.entity.ticket.CallTicketDO;
import com.itxinfei.callcenter.aster.pojo.vo.ticket.TicketDetailVO;
import com.itxinfei.callcenter.aster.pojo.vo.ticket.TicketQueryVO;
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
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.rsp.R;

/**
 * 轻量工单接口。
 *
 * <p>{@code operator} 目前由调用方传入用户 ID。等权限收紧时需要改成从登录态解析，
 * 这里先显式保留参数位，避免以后改动波及前端各处调用。</p>
 *
 * @author 心飞
 */
@Tag(name = "工单")
@RestController
@RequestMapping("/ticket")
@RequiredArgsConstructor
public class CallTicketController {

    private final CallTicketService ticketService;

    @Operation(summary = "建单")
    @PostMapping("/create")
    public R<CallTicketDO> create(@Validated @RequestBody CallTicketDO form,
                                 @RequestParam(required = false) Long operator) {
        return R.data(ticketService.create(form, operator));
    }

    @Operation(summary = "从坐席在途通话建单")
    @PostMapping("/create-from-seat")
    public R<CallTicketDO> createFromSeat(@RequestParam Long seatId,
                                          @RequestParam(required = false) String title,
                                          @RequestParam(required = false) Long operator) {
        return R.data(ticketService.createFromSeat(seatId, title, operator));
    }

    @Operation(summary = "派单")
    @PostMapping("/assign")
    public R<Boolean> assign(@RequestParam Long id,
                             @RequestParam Long assignee,
                             @RequestParam(required = false) Long operator) {
        return R.status(ticketService.assign(id, assignee, operator));
    }

    @Operation(summary = "派给处理组")
    @PostMapping("/assign-group")
    public R<Boolean> assignGroup(@RequestParam Long id,
                                  @RequestParam Long groupId,
                                  @RequestParam(required = false) Long operator) {
        return R.status(ticketService.assignGroup(id, groupId, operator));
    }

    @Operation(summary = "登记处理")
    @PostMapping("/handle")
    public R<Boolean> handle(@RequestParam Long id,
                             @RequestParam(required = false) String remark,
                             @RequestParam(required = false) Long operator) {
        return R.status(ticketService.handle(id, remark, operator));
    }

    @Operation(summary = "关闭工单")
    @PostMapping("/close")
    public R<Boolean> close(@RequestParam Long id,
                            @RequestParam String remark,
                            @RequestParam(required = false) Long operator) {
        return R.status(ticketService.close(id, remark, operator));
    }

    @Operation(summary = "工单分页")
    @GetMapping("/page")
    public R<Pg<CallTicketDO>> page(TicketQueryVO query) {
        return R.data(ticketService.page(query));
    }

    @Operation(summary = "工单详情含流转记录")
    @GetMapping("/detail")
    public R<TicketDetailVO> detail(@RequestParam Long id) {
        return R.data(ticketService.detail(id));
    }
}
