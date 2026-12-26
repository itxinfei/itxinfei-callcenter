package com.itxinfei.callcenter.aster.controller;

import com.itxinfei.callcenter.aster.dbs.entity.dnc.CallDncDO;
import com.itxinfei.callcenter.aster.pojo.vo.dnc.DncImportResultVO;
import com.itxinfei.callcenter.aster.pojo.vo.dnc.DncImportVO;
import com.itxinfei.callcenter.aster.pojo.vo.dnc.DncQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.dnc.DncVO;
import com.itxinfei.callcenter.aster.service.ICallDncService;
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
 * 禁呼名单管理
 *
 * @author itxinfei
 */
@Tag(name = "禁呼名单")
@Validated
@RestController
@RequestMapping("/dnc")
@RequiredArgsConstructor
public class DncController extends BaseController {

    private final ICallDncService callDncService;

    @Operation(summary = "名单分页")
    @GetMapping("/page")
    public R<Pg<DncVO>> page(DncQueryVO query) {
        return R.data(callDncService.page(query));
    }

    @Operation(summary = "名单详情")
    @GetMapping("/{id}")
    public R<DncVO> detail(@Parameter(description = "名单ID") @PathVariable("id") @NotNull Long id) {
        return R.data(callDncService.detail(id));
    }

    @Operation(summary = "新增名单")
    @PostMapping
    public R<Boolean> save(@Valid @RequestBody CallDncDO dnc) {
        return R.status(callDncService.create(dnc));
    }

    @Operation(summary = "编辑名单")
    @PutMapping
    public R<Boolean> update(@Valid @RequestBody CallDncDO dnc) {
        return R.status(callDncService.updateDnc(dnc));
    }

    @Operation(summary = "删除名单")
    @DeleteMapping("/{id}")
    public R<Boolean> remove(@Parameter(description = "名单ID") @PathVariable("id") @NotNull Long id) {
        return R.status(callDncService.delete(id));
    }

    @Operation(summary = "启用/停用名单")
    @PostMapping("/{id}/enabled")
    public R<Boolean> changeEnabled(@Parameter(description = "名单ID") @PathVariable("id") @NotNull Long id,
                                    @Parameter(description = "是否启用") @RequestParam("enabled") @NotNull Boolean enabled) {
        return R.status(callDncService.changeEnabled(id, enabled));
    }

    @Operation(summary = "批量导入", description = "把一批号码加入禁呼名单：规范化后与批内/库内去重，已存在（含停用）跳过")
    @PostMapping("/import")
    public R<DncImportResultVO> importPhones(@Valid @RequestBody DncImportVO request) {
        return R.data(callDncService.importPhones(request));
    }

    @Operation(summary = "命中查询", description = "外呼前校验被叫是否在禁呼名单；号码自动规范化后比对")
    @GetMapping("/check")
    public R<Boolean> check(@Parameter(description = "待校验号码") @RequestParam("phone") @NotNull String phone) {
        return R.data(callDncService.isBlocked(phone));
    }
}
