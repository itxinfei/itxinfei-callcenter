package com.itxinfei.callcenter.aster.controller;

import com.itxinfei.callcenter.aster.dbs.entity.billing.CallBillDailyDO;
import com.itxinfei.callcenter.aster.dbs.entity.billing.CallBudgetDO;
import com.itxinfei.callcenter.aster.dbs.entity.billing.CallLineRateDO;
import com.itxinfei.callcenter.aster.pojo.vo.billing.BillingBudgetVO;
import com.itxinfei.callcenter.aster.pojo.vo.billing.BillingDailyVO;
import com.itxinfei.callcenter.aster.pojo.vo.billing.BillingRateVO;
import com.itxinfei.callcenter.aster.service.billing.IBillDailyService;
import com.itxinfei.callcenter.aster.service.billing.IBudgetService;
import com.itxinfei.callcenter.aster.service.billing.ILineRateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.itxinfei.callcenter.platform.auth.utils.ShieldUtil;
import com.itxinfei.callcenter.platform.controller.BaseController;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.rsp.R;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * 计费成本查询（B1/B2/B3）。
 *
 * <p>只读报表：费率、日终账单、月度预算占用。写入侧（费率维护、预算设置）由管理端表单后续接入。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Tag(name = "计费成本")
@Validated
@RestController
@RequestMapping("/billing")
@RequiredArgsConstructor
public class BillingController extends BaseController {

    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final ILineRateService lineRateService;
    private final IBillDailyService billDailyService;
    private final IBudgetService budgetService;

    @Operation(summary = "费率列表", description = "按维度列出当前租户的费率配置；dimension 不传默认 TRUNK")
    @GetMapping("/rate/list")
    public R<List<BillingRateVO>> rateList(@RequestParam(required = false) String dimension) {
        List<CallLineRateDO> rows = lineRateService.list(dimension == null || dimension.isBlank() ? "TRUNK" : dimension);
        return R.data(rows.stream().map(this::toRateVO).toList());
    }

    @Operation(summary = "日终账单分页", description = "month 格式 yyyy-MM")
    @GetMapping("/daily/page")
    public R<Pg<BillingDailyVO>> dailyPage(@RequestParam String month) {
        Pg<CallBillDailyDO> source = billDailyService.page(month);
        return R.data(Pg.of(source.getTotal(), source.getList().stream().map(this::toDailyVO).toList()));
    }

    @Operation(summary = "月度预算概览", description = "预算、已花费与占用百分比；month 不传默认当前月")
    @GetMapping("/budget/overview")
    public R<BillingBudgetVO> budgetOverview(@RequestParam(required = false) String month) {
        String tenantCode = ShieldUtil.getTenantCode();
        return R.data(budgetService.overview(tenantCode, resolveMonth(month)));
    }

    @Operation(summary = "新增费率", description = "同一维度下对象唯一；未传起收/取整秒数按默认 6/60")
    @PostMapping("/rate")
    public R<Boolean> rateCreate(@Valid @RequestBody CallLineRateDO rate) {
        return R.status(lineRateService.create(rate));
    }

    @Operation(summary = "编辑费率", description = "只允许改金额、取整参数与启用状态")
    @PutMapping("/rate")
    public R<Boolean> rateUpdate(@Valid @RequestBody CallLineRateDO rate) {
        return R.status(lineRateService.update(rate));
    }

    @Operation(summary = "删除费率")
    @DeleteMapping("/rate")
    public R<Boolean> rateRemove(@Parameter(description = "费率ID") @RequestParam("id") @NotNull Long id) {
        return R.status(lineRateService.delete(id));
    }

    @Operation(summary = "启用/停用费率")
    @PutMapping("/rate/enabled")
    public R<Boolean> rateChangeEnabled(@Parameter(description = "费率ID") @RequestParam("id") @NotNull Long id,
                                        @Parameter(description = "是否启用") @RequestParam("enabled") @NotNull Boolean enabled) {
        return R.status(lineRateService.changeEnabled(id, enabled));
    }

    @Operation(summary = "保存月度预算", description = "按「租户+月份」覆盖；停呼开关不传默认开启")
    @PutMapping("/budget")
    public R<Boolean> budgetSave(@Valid @RequestBody CallBudgetDO budget) {
        return R.status(budgetService.save(budget));
    }

    @Operation(summary = "切换达 100% 停呼开关", description = "该月未配置时按最小配置（金额 0）新建一行")
    @PutMapping("/budget/stop-enabled")
    public R<Boolean> budgetChangeStop(@Parameter(description = "月份 yyyy-MM") @RequestParam("month") @NotNull String month,
                                       @Parameter(description = "是否停呼") @RequestParam("enabled") @NotNull Boolean enabled) {
        return R.status(budgetService.changeStopEnabled(month, enabled));
    }

    @Operation(summary = "重算某日账单", description = "先删当日已算行再重跑聚合，用于费率调整后回补历史；date 格式 yyyy-MM-dd")
    @PostMapping("/rebuild")
    public R<Integer> rebuild(@Parameter(description = "日期 yyyy-MM-dd") @RequestParam("date") @NotNull String date) {
        LocalDate parsed;
        try {
            parsed = LocalDate.parse(date);
        } catch (DateTimeParseException e) {
            CallcenterAssert.isTrue(false, CallcenterError.Business, "日期格式应为 yyyy-MM-dd");
            return R.data(0);
        }
        return R.data(billDailyService.rebuild(parsed));
    }

    /** 月份缺省取当前月，避免空值一路传到服务层被当成非法格式。 */
    private String resolveMonth(String month) {
        return month == null || month.isBlank() ? YearMonth.now().toString() : month;
    }

    private BillingRateVO toRateVO(CallLineRateDO row) {
        BillingRateVO vo = new BillingRateVO();
        BeanUtils.copyProperties(row, vo);
        return vo;
    }

    private BillingDailyVO toDailyVO(CallBillDailyDO row) {
        BillingDailyVO vo = new BillingDailyVO();
        BeanUtils.copyProperties(row, vo);
        vo.setRecalculatedAt(row.getRecalculatedAt() == null ? null : row.getRecalculatedAt().format(DATE_TIME));
        return vo;
    }
}
