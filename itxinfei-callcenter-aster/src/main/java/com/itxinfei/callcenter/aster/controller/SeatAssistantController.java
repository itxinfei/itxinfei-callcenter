package com.itxinfei.callcenter.aster.controller;

import com.itxinfei.callcenter.aster.pojo.vo.seat.SuggestionVO;
import com.itxinfei.callcenter.aster.service.ISeatAssistantService;
import com.itxinfei.callcenter.platform.rsp.R;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.List;

/**
 * 坐席实时助手：SSE 推送 AI 会话的实时转写与抢话/静默预警，供坐席单屏聚合展示。
 *
 * @author itxinfei（心飞为你飞）
 */
@Tag(name = "坐席助手")
@Validated
@RestController
@RequestMapping("/seat-assistant")
@RequiredArgsConstructor
public class SeatAssistantController {

    private final ISeatAssistantService seatAssistantService;

    @Operation(summary = "订阅实时助手事件",
            description = "按通话 UniqueID 建立 SSE 长连接，推送客户转写、模型应答、轮次结束与抢话/静默预警；仅限本人坐席的转人工通话")
    @GetMapping("/stream")
    public void stream(@Parameter(description = "通话 UniqueID（call_info.linked_id）", required = true)
                       @RequestParam("linkedId") String linkedId,
                       HttpServletRequest request, HttpServletResponse response) throws IOException {
        seatAssistantService.checkAccess(linkedId);
        seatAssistantService.openStream(linkedId, request, response);
    }

    @Operation(summary = "推荐话术",
            description = "按客户这句话从该通智能体的启用知识库召回片段，最多 3 条；无命中返回空列表")
    @GetMapping("/suggest")
    public R<List<SuggestionVO>> suggest(@Parameter(description = "通话 UniqueID（call_info.linked_id）", required = true)
                                         @RequestParam("linkedId") String linkedId,
                                         @Parameter(description = "客户本句话", required = true)
                                         @RequestParam("text") String text) {
        return R.data(seatAssistantService.suggest(linkedId, text));
    }
}
