package com.qidiangk.xfhj.aster.controller;

import com.qidiangk.xfhj.aster.dbs.entity.quality.QualityInspectDO;
import com.qidiangk.xfhj.aster.pojo.vo.quality.QualityInspectQueryVO;
import com.qidiangk.xfhj.aster.pojo.vo.quality.QualitySummaryVO;
import com.qidiangk.xfhj.aster.service.ICallQualityService;
import com.qidiangk.xfhj.common.validated.group.Validation;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import top.jpower.core.boot.controller.BaseController;
import top.jpower.core.util.rsp.Pg;
import top.jpower.core.util.rsp.R;

/**
 * 录音质检：对通话录音按固定五项打分并留痕
 *
 * @author 心飞
 */
@Tag(name = "录音质检")
@Validated
@RestController
@RequestMapping("/quality")
@RequiredArgsConstructor
public class CallQualityController extends BaseController {

    private final ICallQualityService callQualityService;

    @Operation(summary = "质检分页", description = "支持按通话ID、分机号、等级、质检人筛选")
    @GetMapping("/page")
    public R<Pg<QualityInspectDO>> page(QualityInspectQueryVO query) {
        return R.data(callQualityService.page(query));
    }

    @Operation(summary = "质检汇总", description = "按质检时间区间统计总量、等级分布、五项均分与质检人工作量；时间格式 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss")
    @GetMapping("/summary")
    public R<QualitySummaryVO> summary(
            @Parameter(description = "开始时间") @RequestParam(value = "beginTime", required = false) String beginTime,
            @Parameter(description = "结束时间") @RequestParam(value = "endTime", required = false) String endTime) {
        return R.data(callQualityService.summary(beginTime, endTime));
    }

    @Operation(summary = "质检详情")
    @GetMapping("/{id}")
    public R<QualityInspectDO> detail(@Parameter(description = "质检记录ID") @PathVariable("id") @NotNull Long id) {
        return R.data(callQualityService.detail(id));
    }

    @Operation(summary = "新建质检", description = "通话必须存在；5 项各 0-20 分，totalScore 与 level 由服务端计算；一条通话只能有一条有效质检")
    @PostMapping
    public R<Boolean> save(@Validated(Validation.Create.class) @RequestBody QualityInspectDO inspect) {
        return R.status(callQualityService.create(inspect));
    }

    @Operation(summary = "编辑质检")
    @PutMapping
    public R<Boolean> update(@Validated(Validation.Update.class) @RequestBody QualityInspectDO inspect) {
        return R.status(callQualityService.update(inspect));
    }

    @Operation(summary = "删除质检")
    @DeleteMapping("/{id}")
    public R<Boolean> remove(@Parameter(description = "质检记录ID") @PathVariable("id") @NotNull Long id) {
        return R.status(callQualityService.delete(id));
    }
}
