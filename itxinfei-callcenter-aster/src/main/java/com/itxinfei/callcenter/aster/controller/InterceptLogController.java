package com.itxinfei.callcenter.aster.controller;

import com.itxinfei.callcenter.aster.dbs.entity.intercept.CallInterceptLogDO;
import com.itxinfei.callcenter.aster.pojo.vo.intercept.InterceptLogQueryVO;
import com.itxinfei.callcenter.aster.service.IInterceptLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.itxinfei.callcenter.platform.controller.BaseController;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.rsp.R;

/**
 * 外呼拦截记录（合规留痕）
 *
 * <p>号码在入库时已掩码，页面直接展示掩码值；按时间倒序，供合规抽查与问题定位。</p>
 *
 * @author itxinfei
 */
@Tag(name = "外呼拦截记录")
@Validated
@RestController
@RequestMapping("/intercept")
@RequiredArgsConstructor
public class InterceptLogController extends BaseController {

    private final IInterceptLogService interceptLogService;

    @Operation(summary = "拦截记录分页", description = "支持号码/场景/规则/层级/任务/时间范围筛选")
    @GetMapping("/page")
    public R<Pg<CallInterceptLogDO>> page(InterceptLogQueryVO query) {
        return R.data(interceptLogService.page(query));
    }
}
