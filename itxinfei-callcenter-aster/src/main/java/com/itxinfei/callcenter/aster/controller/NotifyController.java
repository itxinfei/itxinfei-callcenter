package com.itxinfei.callcenter.aster.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import com.itxinfei.callcenter.aster.dbs.entity.ticket.CallNotifyDO;
import com.itxinfei.callcenter.aster.pojo.vo.ticket.NotifyQueryVO;
import com.itxinfei.callcenter.aster.service.INotifyService;
import com.itxinfei.callcenter.platform.auth.utils.ShieldUtil;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.rsp.R;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 站内通知。收件人一律取登录态用户，不接受调用方传入 userId，防止越权读写他人通知。
 *
 * @author itxinfei
 */
@Tag(name = "站内通知")
@RestController
@RequestMapping("/notify")
@RequiredArgsConstructor
public class NotifyController {

    private final INotifyService notifyService;

    @Operation(summary = "未读数")
    @GetMapping("/unread-count")
    public R<Long> unreadCount() {
        return R.data(notifyService.unreadCount(ShieldUtil.getUserId()));
    }

    @Operation(summary = "我的通知分页")
    @GetMapping("/page")
    public R<Pg<CallNotifyDO>> page(NotifyQueryVO query) {
        if (query != null) {
            query.setUserId(ShieldUtil.getUserId());
        }
        return R.data(notifyService.page(query));
    }

    @Operation(summary = "标记一条已读")
    @PostMapping("/read/{id}")
    public R<Boolean> read(@PathVariable("id") Long id) {
        return R.status(notifyService.read(id, ShieldUtil.getUserId()));
    }

    @Operation(summary = "全部已读")
    @PostMapping("/read-all")
    public R<Integer> readAll() {
        return R.data(notifyService.readAll(ShieldUtil.getUserId()));
    }
}
