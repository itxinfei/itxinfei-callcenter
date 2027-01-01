package com.itxinfei.callcenter.aster.controller;

import com.itxinfei.callcenter.aster.pojo.vo.webhook.WebhookLogVO;
import com.itxinfei.callcenter.aster.pojo.vo.webhook.WebhookQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.webhook.WebhookSaveVO;
import com.itxinfei.callcenter.aster.pojo.vo.webhook.WebhookTestVO;
import com.itxinfei.callcenter.aster.pojo.vo.webhook.WebhookTestResultVO;
import com.itxinfei.callcenter.aster.pojo.vo.webhook.WebhookVO;
import com.itxinfei.callcenter.aster.service.IWebhookService;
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
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.rsp.R;

/**
 * Webhook 事件订阅
 *
 * @author itxinfei（心飞为你飞）
 */
@Tag(name = "Webhook 订阅")
@Validated
@RestController
@RequestMapping("/webhook")
@RequiredArgsConstructor
public class WebhookController extends BaseController {

    private final IWebhookService webhookService;

    @Operation(summary = "订阅分页")
    @GetMapping("/page")
    public R<Pg<WebhookVO>> page(WebhookQueryVO query) {
        return R.data(webhookService.page(query));
    }

    @Operation(summary = "订阅详情")
    @GetMapping("/{id}")
    public R<WebhookVO> detail(@Parameter(description = "订阅ID") @PathVariable("id") @NotNull Long id) {
        return R.data(webhookService.detail(id));
    }

    @Operation(summary = "新增订阅", description = "events 留空表示订阅全部事件；enabled 默认启用")
    @PostMapping("/save")
    public R<Boolean> save(@RequestBody @Valid WebhookSaveVO vo) {
        return R.data(webhookService.save(vo));
    }

    @Operation(summary = "修改订阅")
    @PutMapping("/update")
    public R<Boolean> update(@RequestBody @Valid WebhookSaveVO vo) {
        return R.data(webhookService.update(vo));
    }

    @Operation(summary = "删除订阅")
    @DeleteMapping("/{id}")
    public R<Boolean> delete(@Parameter(description = "订阅ID") @PathVariable("id") @NotNull Long id) {
        return R.data(webhookService.delete(id));
    }

    @Operation(summary = "试推测试事件",
            description = "向指定地址推一条测试报文并返回对端结果，不依赖已保存的订阅；用于配置自检")
    @PostMapping("/test")
    public R<WebhookTestResultVO> test(@RequestBody @Valid WebhookTestVO vo) {
        return R.data(webhookService.test(vo));
    }

    @Operation(summary = "重投历史投递记录", description = "按原报文重新推送一次；订阅已被删除或停用时返回 false")
    @PostMapping("/retry/{logId}")
    public R<Boolean> retry(@Parameter(description = "投递记录ID") @PathVariable("logId") @NotNull Long logId) {
        return R.data(webhookService.retry(logId));
    }

    @Operation(summary = "投递记录分页", description = "条件可空；按时间倒序")
    @GetMapping("/log/page")
    public R<Pg<WebhookLogVO>> logPage(
            @Parameter(description = "订阅ID") @RequestParam(value = "webhookId", required = false) Long webhookId,
            @Parameter(description = "事件类型") @RequestParam(value = "eventType", required = false) String eventType,
            @Parameter(description = "是否成功") @RequestParam(value = "success", required = false) Boolean success) {
        return R.data(webhookService.logPage(webhookId, eventType, success));
    }
}
