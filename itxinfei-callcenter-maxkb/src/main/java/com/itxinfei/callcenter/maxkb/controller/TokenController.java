package com.itxinfei.callcenter.maxkb.controller;

import cn.hutool.core.util.StrUtil;
import com.itxinfei.callcenter.maxkb.config.property.MaxKBProperty;
import com.itxinfei.callcenter.maxkb.service.ITokenService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.itxinfei.callcenter.platform.auth.utils.ShieldUtil;
import com.itxinfei.callcenter.platform.controller.BaseController;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.platform.util.ChainMap;

import java.util.Map;

/**
 * MaxKB 访问令牌。
 *
 * @author itxinfei（心飞为你飞）
 */
@Tag(name = "Token")
@RestController
@RequestMapping("/token")
@RequiredArgsConstructor
public class TokenController extends BaseController {

    private final ITokenService tokenService;
    private final MaxKBProperty maxKBProperty;

    @GetMapping
    @Operation(summary = "获取MaxKB超管Token（仅平台管理员）")
    public R<Map<String, String>> token() {
        // 该接口返回 MaxKB 超管令牌，必须限制为平台管理员，防止任意登录用户冒用
        CallcenterAssert.isTrue(ShieldUtil.isRoot(), CallcenterError.Auth, "仅平台管理员可获取 MaxKB 令牌");
        return R.data(ChainMap.<String, String>create()
                .put("baseUrl", StrUtil.removeAllSuffix(StrUtil.blankToDefault(maxKBProperty.getExternalBaseUrl(), maxKBProperty.getBaseUrl()), "/"))
                .put("token", tokenService.getToken(true))
                .build());
    }

}
