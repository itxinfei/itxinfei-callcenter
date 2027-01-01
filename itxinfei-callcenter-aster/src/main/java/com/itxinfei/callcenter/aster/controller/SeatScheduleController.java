package com.itxinfei.callcenter.aster.controller;

import com.itxinfei.callcenter.aster.dbs.entity.seat.CallSeatScheduleDO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.SeatSchedulePageVO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.SeatScheduleQueryVO;
import com.itxinfei.callcenter.aster.service.ISeatScheduleService;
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

/**
 * 坐席排班（某坐席某天上某个班次）。
 *
 * @author itxinfei（心飞为你飞）
 */
@Tag(name = "坐席排班")
@Validated
@RestController
@RequestMapping("/seat-schedule")
@RequiredArgsConstructor
public class SeatScheduleController extends BaseController {

    private final ISeatScheduleService seatScheduleService;

    @Operation(summary = "排班分页", description = "含坐席与班次展示字段")
    @GetMapping("/page")
    public R<Pg<SeatSchedulePageVO>> page(SeatScheduleQueryVO query) {
        return R.data(seatScheduleService.page(query));
    }

    @Operation(summary = "新增排班", description = "同一坐席同一天只允许一条")
    @PostMapping
    public R<Boolean> save(@Valid @RequestBody CallSeatScheduleDO schedule) {
        return R.status(seatScheduleService.create(schedule));
    }

    @Operation(summary = "编辑排班")
    @PutMapping
    public R<Boolean> update(@Valid @RequestBody CallSeatScheduleDO schedule) {
        return R.status(seatScheduleService.updateSchedule(schedule));
    }

    @Operation(summary = "删除排班")
    @DeleteMapping("/{id}")
    public R<Boolean> remove(@Parameter(description = "排班ID") @PathVariable("id") @NotNull Long id) {
        return R.status(seatScheduleService.delete(id));
    }
}
