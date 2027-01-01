package com.itxinfei.callcenter.aster.controller;

import com.itxinfei.callcenter.aster.dbs.entity.dnc.CallDncOverrideDO;
import com.itxinfei.callcenter.aster.pojo.vo.dnc.DncOverrideQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.dnc.DncOverrideVO;
import com.itxinfei.callcenter.aster.service.ICallDncService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.itxinfei.callcenter.platform.controller.BaseController;
import com.itxinfei.callcenter.platform.exception.annotation.OperateLog;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.rsp.R;

import static com.itxinfei.callcenter.platform.exception.annotation.OperateLog.BusinessType.DELETE;
import static com.itxinfei.callcenter.platform.exception.annotation.OperateLog.BusinessType.INSERT;
import static com.itxinfei.callcenter.platform.exception.annotation.OperateLog.BusinessType.UPDATE;

/**
 * DNC 人工覆盖管理（C2）
 *
 * <p>覆盖的判定优先级高于全局/租户名单：allow 放行、block 拉黑；效力分单次、当日、永久，
 * 由服务按效力推导失效时刻（见 {@link com.itxinfei.callcenter.aster.service.impl.CallDncServiceImpl#applyMeta}）。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Tag(name = "DNC 人工覆盖")
@Validated
@RestController
@RequestMapping("/dnc-override")
@RequiredArgsConstructor
public class CallDncOverrideController extends BaseController {

    private final ICallDncService callDncService;

    @Operation(summary = "覆盖分页", description = "当前租户的覆盖记录，按创建时间倒序；「单次」被命中消费后不再出现")
    @GetMapping("/page")
    public R<Pg<DncOverrideVO>> page(DncOverrideQueryVO query) {
        return R.data(callDncService.overridePage(query));
    }

    @Operation(summary = "覆盖详情")
    @GetMapping("/{id}")
    public R<DncOverrideVO> detail(@Parameter(description = "覆盖ID") @PathVariable("id") @NotNull Long id) {
        return R.data(callDncService.overrideDetail(id));
    }

    @Operation(summary = "新增覆盖", description = "号码统一归一化为纯数字；失效时间由效力推导（day=当日 23:59:59，single/permanent 为空），不接受前端传入")
    @OperateLog(title = "新增 DNC 人工覆盖", businessType = INSERT)
    @PostMapping
    public R<Boolean> save(@Valid @RequestBody CallDncOverrideDO override) {
        return R.status(callDncService.createOverride(override));
    }

    @Operation(summary = "编辑覆盖", description = "只改号码、模式与效力；改效力会重算失效时间")
    @OperateLog(title = "编辑 DNC 人工覆盖", businessType = UPDATE)
    @PutMapping
    public R<Boolean> update(@Valid @RequestBody CallDncOverrideDO override) {
        return R.status(callDncService.updateOverride(override));
    }

    @Operation(summary = "删除覆盖", description = "逻辑删除，操作痕迹保留；拦截证据在「拦截记录」")
    @OperateLog(title = "删除 DNC 人工覆盖", businessType = DELETE)
    @DeleteMapping("/{id}")
    public R<Boolean> remove(@Parameter(description = "覆盖ID") @PathVariable("id") @NotNull Long id) {
        return R.status(callDncService.deleteOverride(id));
    }
}
