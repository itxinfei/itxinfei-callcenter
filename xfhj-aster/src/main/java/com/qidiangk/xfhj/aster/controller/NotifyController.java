package com.qidiangk.xfhj.aster.controller;

import com.qidiangk.xfhj.aster.dbs.entity.ticket.CallNotifyDO;
import com.qidiangk.xfhj.aster.pojo.vo.ticket.NotifyQueryVO;
import com.qidiangk.xfhj.aster.service.INotifyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.qidiangk.xfhj.platform.rsp.Pg;
import com.qidiangk.xfhj.platform.rsp.R;

/**
 * 站内通知接口。红点数、列表、已读。
 *
 * <p>{@code userId} 目前由调用方传入，和工单接口的 {@code operator} 一样，等权限收紧后统一从登录态解析。</p>
 *
 * @author 心飞
 */
@Tag(name = "站内通知")
@RestController
@RequestMapping("/notify")
@RequiredArgsConstructor
public class NotifyController {

    private final INotifyService notifyService;

    @Operation(summary = "未读数")
    @GetMapping("/unread-count")
    public R<Long> unreadCount(@RequestParam Long userId) {
        return R.data(notifyService.unreadCount(userId));
    }

    @Operation(summary = "我的通知分页")
    @GetMapping("/page")
    public R<Pg<CallNotifyDO>> page(NotifyQueryVO query) {
        return R.data(notifyService.page(query));
    }

    @Operation(summary = "标记一条已读")
    @PostMapping("/read/{id}")
    public R<Boolean> read(@RequestParam Long id, @RequestParam Long userId) {
        return R.status(notifyService.read(id, userId));
    }

    @Operation(summary = "全部已读")
    @PostMapping("/read-all")
    public R<Integer> readAll(@RequestParam Long userId) {
        return R.data(notifyService.readAll(userId));
    }
}
