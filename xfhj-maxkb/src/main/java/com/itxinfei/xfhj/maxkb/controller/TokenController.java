package com.itxinfei.xfhj.maxkb.controller;

import cn.hutool.core.util.StrUtil;
import com.itxinfei.xfhj.maxkb.config.property.MaxKBProperty;
import com.itxinfei.xfhj.maxkb.service.ITokenService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.itxinfei.xfhj.platform.auth.utils.ShieldUtil;
import com.itxinfei.xfhj.platform.controller.BaseController;
import com.itxinfei.xfhj.platform.exception.XfhjAssert;
import com.itxinfei.xfhj.platform.exception.XfhjError;
import com.itxinfei.xfhj.platform.rsp.R;
import com.itxinfei.xfhj.platform.util.ChainMap;

import java.util.Map;

/**
 * MaxKB 访问令牌。
 *
 * @author mr.g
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
        XfhjAssert.isTrue(ShieldUtil.isRoot(), XfhjError.Auth, "仅平台管理员可获取 MaxKB 令牌");
        return R.data(ChainMap.<String, String>create()
                .put("baseUrl", StrUtil.removeAllSuffix(StrUtil.blankToDefault(maxKBProperty.getExternalBaseUrl(), maxKBProperty.getBaseUrl()), "/"))
                .put("token", tokenService.getToken(true))
                .build());
    }

}
