package com.itxinfei.callcenter.aster.controller;

import com.itxinfei.callcenter.aster.dbs.entity.billing.CallBillDailyDO;
import com.itxinfei.callcenter.aster.dbs.entity.billing.CallLineRateDO;
import com.itxinfei.callcenter.aster.pojo.vo.billing.BillingBudgetVO;
import com.itxinfei.callcenter.aster.pojo.vo.billing.BillingDailyVO;
import com.itxinfei.callcenter.aster.pojo.vo.billing.BillingRateVO;
import com.itxinfei.callcenter.aster.service.billing.IBillDailyService;
import com.itxinfei.callcenter.aster.service.billing.IBudgetService;
import com.itxinfei.callcenter.aster.service.billing.ILineRateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.itxinfei.callcenter.platform.auth.utils.ShieldUtil;
import com.itxinfei.callcenter.platform.controller.BaseController;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.rsp.R;

import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 计费成本查询（B1/B2/B3）。
 *
 * <p>只读报表：费率、日终账单、月度预算占用。写入侧（费率维护、预算设置）由管理端表单后续接入。</p>
 *
 * @author itxinfei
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
        return R.data(budgetService.overview(tenantCode, month));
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
