package com.itxinfei.callcenter.aster.controller;

import com.itxinfei.callcenter.aster.service.realtime.CallRealtimeTurnService;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrDetailVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.AiShareVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CallInfoVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrMessageVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrTranscriptVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrTurnVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.TransferVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrDimensionStatVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrRecordingContentVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrRecordingVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrStatsVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.SeatWorktimeVO;
import com.itxinfei.callcenter.aster.service.ICallCdrService;
import com.itxinfei.callcenter.aster.service.IRecordTranscriptService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import com.itxinfei.callcenter.platform.auth.utils.ShieldUtil;
import com.itxinfei.callcenter.platform.controller.BaseController;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import org.springframework.http.MediaType;
import com.itxinfei.callcenter.platform.exception.annotation.OperateLog;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.rsp.R;

import static com.itxinfei.callcenter.platform.exception.annotation.OperateLog.BusinessType.EXPORT;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 通话记录与录音查询
 *
 * @author itxinfei（心飞为你飞）
 */
@Tag(name = "通话记录")
@Validated
@RestController
@RequestMapping("/cdr")
@RequiredArgsConstructor
public class CdrController extends BaseController {

    private final ICallCdrService callCdrService;
    private final CallRealtimeTurnService realtimeTurnService;
    private final IRecordTranscriptService recordTranscriptService;

    @Operation(summary = "通话记录分页", description = "只读查询，数据由 Asterisk 呼叫链路写入。时间支持 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss")
    @GetMapping("/page")
    public R<Pg<CallInfoVO>> page(CdrQueryVO query) {
        return R.data(callCdrService.page(query));
    }

    @Operation(summary = "通话概览统计", description = "按天统计通话量、接通率、AI 完成率与平均时长；不传日期取今天")
    @GetMapping("/stats")
    public R<CdrStatsVO> stats(@Parameter(description = "统计日期 yyyy-MM-dd")
                               @RequestParam(value = "date", required = false) String date) {
        return R.data(callCdrService.stats(date));
    }

    @Operation(summary = "AI 与人工服务占比",
            description = "按区间统计已接听通话中 AI 独立完成、转人工、其他人工处理的占比；begin/end 为 yyyy-MM-dd 闭区间，不传取今天")
    @GetMapping("/ai-share")
    public R<AiShareVO> aiShare(@Parameter(description = "开始日期 yyyy-MM-dd，不传取今天")
                                @RequestParam(value = "begin", required = false) String begin,
                                @Parameter(description = "结束日期 yyyy-MM-dd，不传取今天")
                                @RequestParam(value = "end", required = false) String end) {
        return R.data(callCdrService.aiShare(begin, end));
    }

    @Operation(summary = "坐席工时",
            description = "按区间统计各坐席在线 / 通话 / 示忙 / 空闲时长与占用率（占用率=(通话+示忙)/在线），"
                    + "并叠加排班计划：planSeconds=班次按区间裁剪后的应在线时长，diffSeconds=在线-计划，completionRate=在线/计划；"
                    + "实际数据源为坐席状态流水 call_seat_state_log，计划来自 call_seat_schedule + call_shift；"
                    + "begin/end 为 yyyy-MM-dd 闭区间，不传取今天；只返回有在线时长或有排班的坐席（有排班未出勤也列出）")
    @GetMapping("/seat-worktime")
    public R<List<SeatWorktimeVO>> seatWorktime(@Parameter(description = "开始日期 yyyy-MM-dd，不传取今天")
                                                @RequestParam(value = "begin", required = false) String begin,
                                                @Parameter(description = "结束日期 yyyy-MM-dd，不传取今天")
                                                @RequestParam(value = "end", required = false) String end) {
        return R.data(callCdrService.seatWorktime(begin, end));
    }

    @Operation(summary = "坐席/线路维度报表",
            description = "dimension=seat 按最后处理分机聚合，dimension=line 按中继线路聚合；筛选条件与 /cdr/page 一致，最多返回 200 个维度行")
    @GetMapping("/report")
    public R<List<CdrDimensionStatVO>> report(
            @Parameter(description = "维度 seat 或 line") @RequestParam(value = "dimension", defaultValue = "seat") String dimension,
            CdrQueryVO query) {
        return R.data(callCdrService.report(dimension, query));
    }

    @Operation(summary = "导出通话记录", description = "按当前筛选条件导出 CSV（UTF-8 BOM），单次最多 2 万行")
    @OperateLog(title = "导出通话记录", businessType = EXPORT)
    @GetMapping("/export")
    public void export(CdrQueryVO query, HttpServletResponse response) throws IOException {
        byte[] data = callCdrService.exportCsv(query);
        // 导出物是否含明文号码，显式回给调用方（默认脱敏=on；仅显式传 mask=false 才 off）
        response.setHeader("X-Cdr-Mask", Boolean.FALSE.equals(query.getMask()) ? "off" : "on");
        // 水印口径：文件名带导出人 + 秒级时间戳，谁导出的文件流出去了也能对上人
        String operator = sanitizeFileNamePart(ShieldUtil.getUserName());
        String fileName = "通话记录_" + (Fc.isBlank(operator) ? "未知" : operator) + "_"
                + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss")) + ".csv";
        response.setContentType("text/csv;charset=UTF-8");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader("Content-Disposition", "attachment; filename*=UTF-8''"
                + URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20"));
        response.setContentLength(data.length);
        response.getOutputStream().write(data);
        response.flushBuffer();
    }

    /**
     * 文件名片段清洗：去掉 Windows/Unix 路径分隔符与通配符，避免导出人姓名把文件名搞坏。
     */
    private String sanitizeFileNamePart(String value) {
        if (Fc.isBlank(value)) {
            return "";
        }
        return value.replaceAll("[\\\\/:*?\"<>|\\s]+", "_");
    }

    @Operation(summary = "通话记录详情", description = "包含对话明细与转接链路")
    @GetMapping("/{id}")
    public R<CdrDetailVO> detail(@Parameter(description = "通话记录ID")
                                 @PathVariable("id") @NotNull Long id) {
        return R.data(callCdrService.detail(id));
    }

    @Operation(summary = "对话明细", description = "type 0 用户、1 客服、2 转接客服")
    @GetMapping("/{id}/messages")
    public R<List<CdrMessageVO>> messages(@Parameter(description = "通话记录ID")
                                              @PathVariable("id") @NotNull Long id) {
        return R.data(callCdrService.messages(id));
    }

    @Operation(summary = "转接链路", description = "按开始时间正序")
    @GetMapping("/{id}/transfers")
    public R<List<TransferVO>> transfers(@Parameter(description = "通话记录ID")
                                                 @PathVariable("id") @NotNull Long id) {
        return R.data(callCdrService.transfers(id));
    }

    @Operation(summary = "实时对话轮次", description = "AI 通话的轮次级留档：第几句、模型整段应答、是否被打断；按轮次序号升序")
    @GetMapping("/{id}/turns")
    public R<List<CdrTurnVO>> turns(@Parameter(description = "通话记录ID")
                                             @PathVariable("id") @NotNull Long id) {
        return R.data(realtimeTurnService.listByCallId(id));
    }

    @Operation(summary = "录音标识", description = "数字 fileId 返回文件服务相对地址，Asterisk 本地路径只返回原值")
    @GetMapping("/{id}/recording")
    public R<CdrRecordingVO> recording(@Parameter(description = "通话记录ID")
                                       @PathVariable("id") @NotNull Long id) {
        return R.data(callCdrService.recording(id));
    }

    @Operation(summary = "录音内容", description = "按通话记录取对象存储录音字节；归属校验在服务端，跨租户 / 不存在报录音不存在")
    @GetMapping(value = "/{id}/recording/content", produces = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    public void recordingContent(@Parameter(description = "通话记录ID")
                                 @PathVariable("id") @NotNull Long id,
                                 HttpServletResponse response) throws IOException {
        CdrRecordingContentVO content = callCdrService.recordingContent(id);
        CallcenterAssert.notNull(content, CallcenterError.NotFind, "录音不存在");
        byte[] data = content.getData();
        String name = Fc.isBlank(content.getName()) ? ("recording-" + id) : content.getName();
        response.setContentType(Fc.isBlank(content.getContentType())
                ? MediaType.APPLICATION_OCTET_STREAM_VALUE : content.getContentType());
        response.setHeader("Content-Disposition", "inline; filename*=UTF-8''"
                + URLEncoder.encode(name, StandardCharsets.UTF_8).replace("+", "%20"));
        response.setContentLength(data.length);
        response.getOutputStream().write(data);
        response.flushBuffer();
    }

    @Operation(summary = "录音转写文本", description = "人工/纯 IVR 通话的录音 ASR 全文；一段录音一条（主录音+各转接段），未触发或无录音返回空列表")
    @GetMapping("/{id}/transcript")
    public R<List<CdrTranscriptVO>> transcript(
            @Parameter(description = "通话记录ID") @PathVariable("id") @NotNull Long id) {
        return R.data(recordTranscriptService.listByCallId(id));
    }

    @Operation(summary = "重试录音转写", description = "转写失败或漏转时手动补一次；已成功转写的直接返回成功")
    @PostMapping("/{id}/transcript/retry")
    public R<Boolean> retryTranscript(@Parameter(description = "通话记录ID") @PathVariable("id") @NotNull Long id) {
        return R.data(recordTranscriptService.retry(id));
    }
}
