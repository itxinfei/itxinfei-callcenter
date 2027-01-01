package com.itxinfei.callcenter.system.controller.api;

import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.system.api.feign.ParamsClient;
import com.itxinfei.callcenter.system.service.params.CoreParamService;

/**
 * 
 * @author itxinfei（心飞为你飞）
 */
@Hidden
@RestController
@RequestMapping("/feign/core/param")
@RequiredArgsConstructor
public class ParamsClientController implements ParamsClient {

    private final CoreParamService paramService;

    @Override
    @Operation(summary = "通过Code获取参数值")
    @GetMapping(value = "/queryByCode", produces="application/json")
    public R<String> queryByCode(@RequestParam("code") String code){
        return R.data(paramService.selectByCode(code));
    }

}
