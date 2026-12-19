package com.itxinfei.callcenter.aster.controller;

import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallSummaryDO;
import com.itxinfei.callcenter.aster.pojo.vo.summary.SummaryListVO;
import com.itxinfei.callcenter.aster.pojo.vo.summary.SummaryQueryVO;
import com.itxinfei.callcenter.aster.service.ICallSummaryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.itxinfei.callcenter.platform.controller.BaseController;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.rsp.R;

/**
 * AI 通话摘要：列表、详情与手动重新生成
 *
 * @author itxinfei
 */
@Tag(name = "AI 通话摘要")
@Validated
@RestController
@RequestMapping("/summary")
@RequiredArgsConstructor
public class SummaryController extends BaseController {

    private final ICallSummaryService callSummaryService;

    @Operation(summary = "摘要分页", description = "按通话ID/号码/意向等级过滤，分页参数走框架上下文")
    @GetMapping("/page")
    public R<Pg<SummaryListVO>> page(SummaryQueryVO query) {
        return R.data(callSummaryService.page(query));
    }

    @Operation(summary = "摘要详情")
    @GetMapping("/{callId}")
    public R<CallSummaryDO> detail(@PathVariable Long callId) {
        return R.data(callSummaryService.detail(callId));
    }

    @Operation(summary = "重新生成摘要", description = "同步调用大模型；未配置 API Key 或无轮次文本时跳过，失败只记日志")
    @PostMapping("/regenerate/{callId}")
    public R<Void> regenerate(@PathVariable Long callId) {
        callSummaryService.regenerate(callId);
        return R.status(true);
    }
}
