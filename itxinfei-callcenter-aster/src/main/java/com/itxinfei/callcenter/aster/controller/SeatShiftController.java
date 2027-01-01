package com.itxinfei.callcenter.aster.controller;

import com.itxinfei.callcenter.aster.dbs.entity.seat.CallShiftDO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.ShiftQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.ShiftVO;
import com.itxinfei.callcenter.aster.service.ICallShiftService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import com.itxinfei.callcenter.platform.controller.BaseController;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.rsp.R;

import java.util.List;

/**
 * 坐席班次管理（模板）。
 *
 * @author itxinfei（心飞为你飞）
 */
@Tag(name = "坐席班次")
@Validated
@RestController
@RequestMapping("/seat-shift")
@RequiredArgsConstructor
public class SeatShiftController extends BaseController {

    private final ICallShiftService callShiftService;

    @Operation(summary = "班次分页")
    @GetMapping("/page")
    public R<Pg<ShiftVO>> page(ShiftQueryVO query) {
        return R.data(callShiftService.page(query));
    }

    @Operation(summary = "启用中的班次列表", description = "供排班下拉选择")
    @GetMapping("/list")
    public R<List<ShiftVO>> list() {
        return R.data(callShiftService.listEnabled());
    }

    @Operation(summary = "新增班次")
    @PostMapping
    public R<Boolean> save(@Valid @RequestBody CallShiftDO shift) {
        return R.status(callShiftService.create(shift));
    }

    @Operation(summary = "编辑班次")
    @PutMapping
    public R<Boolean> update(@Valid @RequestBody CallShiftDO shift) {
        return R.status(callShiftService.updateShift(shift));
    }

    @Operation(summary = "删除班次", description = "仍被排班引用的班次不允许删除")
    @DeleteMapping("/{id}")
    public R<Boolean> remove(@Parameter(description = "班次ID") @PathVariable("id") @NotNull Long id) {
        return R.status(callShiftService.delete(id));
    }

    @Operation(summary = "切换班次启停状态")
    @PostMapping("/{id}/enabled")
    public R<Boolean> changeEnabled(@Parameter(description = "班次ID") @PathVariable("id") @NotNull Long id,
                                    @Parameter(description = "是否启用") @RequestParam("enabled") @NotNull Boolean enabled) {
        return R.status(callShiftService.changeEnabled(id, enabled));
    }
}
