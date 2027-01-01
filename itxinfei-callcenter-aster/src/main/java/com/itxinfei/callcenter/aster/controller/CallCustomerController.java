package com.itxinfei.callcenter.aster.controller;

import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.dbs.entity.customer.CallCustomerDO;
import com.itxinfei.callcenter.aster.pojo.dto.CallControlOriginateDTO;
import com.itxinfei.callcenter.aster.pojo.vo.call.CallControlCallVO;
import com.itxinfei.callcenter.aster.pojo.vo.customer.CustomerVO;
import com.itxinfei.callcenter.aster.service.ICallControlService;
import com.itxinfei.callcenter.aster.service.support.CallCustomerService;
import com.itxinfei.callcenter.aster.service.support.ScreenPopService;
import com.itxinfei.callcenter.common.validated.group.Validation;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.itxinfei.callcenter.platform.auth.utils.ShieldUtil;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.platform.util.Fc;

/**
 * 客户档案接口。
 *
 * <p>出参一律脱敏，全号不出服务端。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Tag(name = "客户档案")
@RestController
@RequestMapping("/customer")
@RequiredArgsConstructor
public class CallCustomerController {

    private final CallCustomerService customerService;
    private final ScreenPopService screenPopService;
    private final ICallControlService callControlService;

    @Operation(summary = "在弹屏里就地建档：号码由后端从在途通话补齐")
    @PostMapping("/save-from-seat")
    public R<CustomerVO> saveFromSeat(@RequestParam Long seatId,
                                      @Validated @RequestBody CallCustomerDO form) {
        CallInfoDO call = screenPopService.currentCallBySeat(seatId);
        // D-T12-02：业务校验统一 CallcenterException（Business=300），不再落 500「系统繁忙」
        CallcenterAssert.isTrue(call != null && Fc.isNotBlank(call.getPhone()),
                CallcenterError.Business, "该坐席当前没有在途通话，无法建档");
        form.setPhone(call.getPhone());
        return R.data(customerService.save(form, currentOperator()));
    }

    @Operation(summary = "分页查询")
    @GetMapping("/page")
    public R<Pg<CustomerVO>> page(@RequestParam(required = false) String keyword,
                                  @RequestParam(required = false) Integer level) {
        return R.data(customerService.page(keyword, level));
    }

    @Operation(summary = "建档，同号重复提交视为更新")
    @PostMapping("/save")
    public R<CustomerVO> save(@Validated(Validation.Create.class) @RequestBody CallCustomerDO form) {
        return R.data(customerService.save(form, currentOperator()));
    }

    @Operation(summary = "更新档案")
    @PostMapping("/update")
    public R<CustomerVO> update(@Validated(Validation.Update.class) @RequestBody CallCustomerDO form) {
        return R.data(customerService.update(form, currentOperator()));
    }

    @Operation(summary = "删除档案")
    @PostMapping("/remove")
    public R<Boolean> remove(@RequestParam Long id) {
        return R.data(customerService.remove(id));
    }

    @Operation(summary = "按客户档案回拨",
            description = "全号只在服务端取，前端只传客户 id，号码不进浏览器；先振铃坐席话机，接听后拨客户")
    @PostMapping("/{id}/dial")
    public R<CallControlCallVO> dial(@PathVariable("id") Long id,
                                     @RequestParam Long seatId,
                                     @RequestParam(required = false) String device) {
        CallCustomerDO entity = customerService.getById(id);
        CallcenterAssert.isTrue(entity != null && Fc.isNotBlank(entity.getPhone()),
                CallcenterError.Business, "客户档案不存在或号码为空");
        // 档案里的号码可能带空格、横线，拨号前只留可拨字符
        String dialable = entity.getPhone().replaceAll("[^0-9*#+]", "");
        CallcenterAssert.isTrue(Fc.isNotBlank(dialable) && dialable.length() >= 2,
                CallcenterError.Business, "客户号码里没有可拨的字符");
        CallControlOriginateDTO request = new CallControlOriginateDTO();
        request.setSeatId(seatId);
        request.setTarget(dialable);
        if (Fc.isNotBlank(device)) {
            request.setDevice(device);
        }
        return R.data(callControlService.originate(request));
    }

    /**
     * 当前登录用户 ID；未登录直接拒绝，避免 createUser/updateUser 被参数伪造。
     */
    private Long currentOperator() {
        Long userId = ShieldUtil.getUserId();
        // D-T12-02：登录态缺失统一 CallcenterError.Auth（401），与 PlatformTenantServiceImpl 同口径
        CallcenterAssert.notNull(userId, CallcenterError.Auth, "用户未登录");
        return userId;
    }
}
