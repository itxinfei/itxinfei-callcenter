package com.itxinfei.callcenter.aster.controller;

import com.itxinfei.callcenter.aster.pojo.vo.sla.SlaReportVO;
import com.itxinfei.callcenter.aster.service.ICallSlaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.itxinfei.callcenter.platform.controller.BaseController;
import com.itxinfei.callcenter.platform.rsp.R;

/**
 * SLA 报表
 *
 * @author itxinfei（心飞为你飞）
 */
@Tag(name = "SLA 报表")
@Validated
@RestController
@RequestMapping("/sla")
@RequiredArgsConstructor
public class SlaController extends BaseController {

    private final ICallSlaService callSlaService;

    @Operation(summary = "SLA 报表",
            description = "按天或区间统计进队、接听、放弃、平均等待与 20 秒服务水平，附 24 小时趋势和队列维度；"
                    + "数据来自 call_queue_event，没有事件时返回全 0。begin/end 都不传取今天")
    @GetMapping("/report")
    public R<SlaReportVO> report(
            @Parameter(description = "开始日期 yyyy-MM-dd") @RequestParam(value = "begin", required = false) String begin,
            @Parameter(description = "结束日期 yyyy-MM-dd") @RequestParam(value = "end", required = false) String end,
            @Parameter(description = "队列名过滤，留空为全部队列") @RequestParam(value = "queueName", required = false) String queueName,
            @Parameter(description = "队列维度最多返回行数，默认 200") @RequestParam(value = "limit", defaultValue = "200") int limit) {
        return R.data(callSlaService.report(begin, end, queueName, limit));
    }
}
