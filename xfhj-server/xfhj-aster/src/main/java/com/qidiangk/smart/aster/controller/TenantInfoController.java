package com.qidiangk.smart.aster.controller;

import com.qidiangk.smart.aster.pojo.vo.platform.PlatformTenantVO;
import com.qidiangk.smart.aster.service.IPlatformTenantService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import top.jpower.core.boot.controller.BaseController;
import top.jpower.core.util.rsp.R;

/**
 * 当前租户信息与配额，供前端顶栏使用。
 */
@Tag(name = "当前租户")
@Validated
@RestController
@RequestMapping("/tenant")
@RequiredArgsConstructor
public class TenantInfoController extends BaseController {

    private final IPlatformTenantService platformTenantService;

    @Operation(summary = "当前登录租户")
    @GetMapping("/current")
    public R<PlatformTenantVO> current() {
        return R.data(platformTenantService.current());
    }

    @Operation(summary = "当前租户配额用量")
    @GetMapping("/quota")
    public R<PlatformTenantVO> quota() {
        return R.data(platformTenantService.current());
    }
}
