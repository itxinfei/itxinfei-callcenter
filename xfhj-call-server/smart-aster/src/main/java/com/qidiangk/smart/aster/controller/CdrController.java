package com.qidiangk.smart.aster.controller;

import com.qidiangk.smart.aster.dbs.entity.cdr.CallInfoDO;
import com.qidiangk.smart.aster.dbs.entity.cdr.CallInfoDetailDO;
import com.qidiangk.smart.aster.dbs.entity.cdr.CallTransferInfoDO;
import com.qidiangk.smart.aster.pojo.vo.cdr.CdrDetailVO;
import com.qidiangk.smart.aster.pojo.vo.cdr.CdrQueryVO;
import com.qidiangk.smart.aster.pojo.vo.cdr.CdrRecordingVO;
import com.qidiangk.smart.aster.pojo.vo.cdr.CdrStatsVO;
import com.qidiangk.smart.aster.service.ICallCdrService;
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

import java.util.List;

/**
 * 通话记录与录音查询
 *
 * @author 心飞
 */
@Tag(name = "通话记录")
@Validated
@RestController
@RequestMapping("/cdr")
@RequiredArgsConstructor
public class CdrController extends BaseController {

    private final ICallCdrService callCdrService;

    @Operation(summary = "通话记录分页", description = "只读查询，数据由 Asterisk 呼叫链路写入。时间支持 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss")
    @GetMapping("/page")
    public R<Pg<CallInfoDO>> page(CdrQueryVO query) {
        return R.data(callCdrService.page(query));
    }

    @Operation(summary = "通话概览统计", description = "按天统计通话量、接通率、AI 完成率与平均时长；不传日期取今天")
    @GetMapping("/stats")
    public R<CdrStatsVO> stats(@Parameter(description = "统计日期 yyyy-MM-dd")
                               @RequestParam(value = "date", required = false) String date) {
        return R.data(callCdrService.stats(date));
    }

    @Operation(summary = "通话记录详情", description = "包含对话明细与转接链路")
    @GetMapping("/{id}")
    public R<CdrDetailVO> detail(@Parameter(description = "通话记录ID")
                                 @PathVariable("id") @NotNull Long id) {
        return R.data(callCdrService.detail(id));
    }

    @Operation(summary = "对话明细", description = "type 0 用户、1 客服、2 转接客服")
    @GetMapping("/{id}/messages")
    public R<List<CallInfoDetailDO>> messages(@Parameter(description = "通话记录ID")
                                              @PathVariable("id") @NotNull Long id) {
        return R.data(callCdrService.messages(id));
    }

    @Operation(summary = "转接链路", description = "按开始时间正序")
    @GetMapping("/{id}/transfers")
    public R<List<CallTransferInfoDO>> transfers(@Parameter(description = "通话记录ID")
                                                 @PathVariable("id") @NotNull Long id) {
        return R.data(callCdrService.transfers(id));
    }

    @Operation(summary = "录音标识", description = "数字 fileId 返回文件服务相对地址，Asterisk 本地路径只返回原值")
    @GetMapping("/{id}/recording")
    public R<CdrRecordingVO> recording(@Parameter(description = "通话记录ID")
                                       @PathVariable("id") @NotNull Long id) {
        return R.data(callCdrService.recording(id));
    }
}
