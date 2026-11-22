package com.qidiangk.smart.aster.controller;

import com.qidiangk.smart.aster.constants.SeatStatusEnum;
import com.qidiangk.smart.aster.dbs.entity.seat.CallSeatDO;
import com.qidiangk.smart.aster.pojo.vo.seat.SeatQueryVO;
import com.qidiangk.smart.aster.service.ICallSeatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import top.jpower.core.boot.controller.BaseController;
import top.jpower.core.util.rsp.Pg;
import top.jpower.core.util.rsp.R;

/**
 * 人工坐席管理
 *
 * @author 心飞
 */
@Tag(name = "坐席管理")
@Validated
@RestController
@RequestMapping("/seat")
@RequiredArgsConstructor
public class SeatController extends BaseController {

    private final ICallSeatService callSeatService;

    @Operation(summary = "坐席分页")
    @GetMapping("/page")
    public R<Pg<CallSeatDO>> page(SeatQueryVO query) {
        return R.data(callSeatService.page(query));
    }

    @Operation(summary = "坐席详情")
    @GetMapping("/{id}")
    public R<CallSeatDO> detail(@Parameter(description = "坐席ID") @PathVariable("id") @NotNull Long id) {
        return R.data(callSeatService.getById(id));
    }

    @Operation(summary = "新增坐席")
    @PostMapping
    public R<Boolean> save(@Valid @RequestBody CallSeatDO seat) {
        return R.status(callSeatService.create(seat));
    }

    @Operation(summary = "编辑坐席")
    @PutMapping
    public R<Boolean> update(@Valid @RequestBody CallSeatDO seat) {
        return R.status(callSeatService.updateSeat(seat));
    }

    @Operation(summary = "删除坐席")
    @DeleteMapping("/{id}")
    public R<Boolean> remove(@Parameter(description = "坐席ID") @PathVariable("id") @NotNull Long id) {
        return R.status(callSeatService.removeById(id));
    }

    @Operation(summary = "切换坐席状态")
    @PostMapping("/{id}/status")
    public R<Boolean> changeStatus(@Parameter(description = "坐席ID") @PathVariable("id") @NotNull Long id,
                                   @Parameter(description = "状态 0:离线 1:空闲 2:通话中 3:小休 4:话后处理")
                                   @RequestParam("status") @NotNull Integer status) {
        return R.status(callSeatService.changeStatus(id, SeatStatusEnum.valueOf(status)));
    }

    @Operation(summary = "绑定分机")
    @PostMapping("/{id}/bind-extension")
    public R<Boolean> bindExtension(@Parameter(description = "坐席ID") @PathVariable("id") @NotNull Long id,
                                    @Parameter(description = "分机号") @RequestParam("extension") @NotBlank String extension) {
        return R.status(callSeatService.bindExtension(id, extension));
    }
}
