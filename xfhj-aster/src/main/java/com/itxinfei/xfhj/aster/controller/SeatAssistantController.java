package com.itxinfei.xfhj.aster.controller;

import com.itxinfei.xfhj.aster.service.ISeatAssistantService;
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

/**
 * 坐席实时助手：SSE 推送 AI 会话的实时转写与抢话/静默预警，供坐席单屏聚合展示。
 *
 * @author 心飞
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
}
