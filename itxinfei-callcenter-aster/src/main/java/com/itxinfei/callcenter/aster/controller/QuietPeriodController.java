package com.itxinfei.callcenter.aster.controller;

import com.itxinfei.callcenter.aster.dbs.entity.quiet.CallQuietPeriodDO;
import com.itxinfei.callcenter.aster.pojo.vo.quiet.CallQuietPeriodVO;
import com.itxinfei.callcenter.aster.service.IQuietPeriodService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.itxinfei.callcenter.platform.controller.BaseController;
import com.itxinfei.callcenter.platform.exception.annotation.OperateLog;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantConstant;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantContextHolder;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.platform.util.Fc;

import java.time.LocalTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.itxinfei.callcenter.platform.exception.annotation.OperateLog.BusinessType.DELETE;
import static com.itxinfei.callcenter.platform.exception.annotation.OperateLog.BusinessType.INSERT;
import static com.itxinfei.callcenter.platform.exception.annotation.OperateLog.BusinessType.UPDATE;

/**
 * 租户禁呼时段管理（C1）
 *
 * <p>时段是外呼守卫的合规开关：命中即拦，命中记录写 call_intercept_log。默认不配置 = 不拦截。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Tag(name = "禁呼时段")
@Validated
@RestController
@RequestMapping("/quiet-period")
@RequiredArgsConstructor
public class QuietPeriodController extends BaseController {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    private final IQuietPeriodService quietPeriodService;

    @Operation(summary = "时段列表", description = "当前租户全部时段（含停用），按起点升序")
    @GetMapping("/list")
    public R<List<CallQuietPeriodVO>> list() {
        return R.data(quietPeriodService.list());
    }

    @Operation(summary = "当前是否处于禁呼时段", description = "返回 quiet 与命中的时段，用于页面提示与联调核对")
    @GetMapping("/now")
    public R<Map<String, Object>> now() {
        String tenant = Fc.toStr(TenantContextHolder.getTenantCode(), TenantConstant.DEFAULT_TENANT_CODE);
        Optional<CallQuietPeriodVO> hit = quietPeriodService.currentQuietPeriod(tenant, LocalTime.now(ZONE));
        Map<String, Object> data = new HashMap<>(2);
        data.put("quiet", hit.isPresent());
        data.put("period", hit.orElse(null));
        return R.data(data);
    }

    @Operation(summary = "新增时段")
    @OperateLog(title = "新增禁呼时段", businessType = INSERT)
    @PostMapping
    public R<Boolean> save(@Valid @RequestBody CallQuietPeriodDO period) {
        return R.status(quietPeriodService.save(period));
    }

    @Operation(summary = "编辑时段")
    @OperateLog(title = "编辑禁呼时段", businessType = UPDATE)
    @PutMapping
    public R<Boolean> update(@Valid @RequestBody CallQuietPeriodDO period) {
        return R.status(quietPeriodService.updatePeriod(period));
    }

    @Operation(summary = "删除时段")
    @OperateLog(title = "删除禁呼时段", businessType = DELETE)
    @DeleteMapping("/{id}")
    public R<Boolean> remove(@Parameter(description = "时段ID") @PathVariable("id") @NotNull Long id) {
        return R.status(quietPeriodService.delete(id));
    }

    @Operation(summary = "启用/停用时段")
    @OperateLog(title = "启用/停用禁呼时段", businessType = UPDATE)
    @PostMapping("/{id}/enabled")
    public R<Boolean> changeEnabled(@Parameter(description = "时段ID") @PathVariable("id") @NotNull Long id,
                                    @Parameter(description = "是否启用") @RequestParam("enabled") @NotNull Boolean enabled) {
        return R.status(quietPeriodService.changeEnabled(id, enabled));
    }
}
