package com.qidiangk.xfhj.aster.controller;

import com.qidiangk.xfhj.aster.dbs.entity.cdr.CallInfoDO;
import com.qidiangk.xfhj.aster.dbs.entity.customer.CallCustomerDO;
import com.qidiangk.xfhj.aster.pojo.vo.customer.CustomerVO;
import com.qidiangk.xfhj.aster.service.support.CallCustomerService;
import com.qidiangk.xfhj.aster.service.support.ScreenPopService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import top.jpower.core.util.rsp.Pg;
import top.jpower.core.util.rsp.R;
import top.jpower.core.util.utils.Fc;

/**
 * 客户档案接口。
 *
 * <p>出参一律脱敏，全号不出服务端。</p>
 *
 * @author 心飞
 */
@Tag(name = "客户档案")
@RestController
@RequestMapping("/customer")
@RequiredArgsConstructor
public class CallCustomerController {

    private final CallCustomerService customerService;
    private final ScreenPopService screenPopService;

    @Operation(summary = "在弹屏里就地建档：号码由后端从在途通话补齐")
    @PostMapping("/save-from-seat")
    public R<CustomerVO> saveFromSeat(@RequestParam Long seatId,
                                      @RequestBody CallCustomerDO form,
                                      @RequestParam(required = false) Long operator) {
        CallInfoDO call = screenPopService.currentCallBySeat(seatId);
        if (call == null || Fc.isBlank(call.getPhone())) {
            throw new IllegalStateException("该坐席当前没有在途通话，无法建档");
        }
        form.setPhone(call.getPhone());
        return R.data(customerService.save(form, operator));
    }

    @Operation(summary = "分页查询")
    @GetMapping("/page")
    public R<Pg<CustomerVO>> page(@RequestParam(required = false) String keyword,
                                  @RequestParam(required = false) Integer level) {
        return R.data(customerService.page(keyword, level));
    }

    @Operation(summary = "建档，同号重复提交视为更新")
    @PostMapping("/save")
    public R<CustomerVO> save(@RequestBody CallCustomerDO form,
                              @RequestParam(required = false) Long operator) {
        return R.data(customerService.save(form, operator));
    }

    @Operation(summary = "更新档案")
    @PostMapping("/update")
    public R<CustomerVO> update(@RequestBody CallCustomerDO form,
                                @RequestParam(required = false) Long operator) {
        return R.data(customerService.update(form, operator));
    }

    @Operation(summary = "删除档案")
    @PostMapping("/remove")
    public R<Boolean> remove(@RequestParam Long id) {
        return R.data(customerService.remove(id));
    }
}
