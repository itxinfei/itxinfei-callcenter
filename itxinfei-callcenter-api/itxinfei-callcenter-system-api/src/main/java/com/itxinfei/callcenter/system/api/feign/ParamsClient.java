package com.itxinfei.callcenter.system.api.feign;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import com.itxinfei.callcenter.common.constants.AppConstant;
import com.itxinfei.callcenter.platform.rsp.R;

/**
 * 系统参数客户端
 *
 * @author itxinfei（心飞为你飞）
 */
@FeignClient(name = AppConstant.ITXINFEI_CALLCENTER_SYSTEM, fallback = ParamsClientFallback.class, path = "/feign/core/param")
public interface ParamsClient {

    /**
     * 查询系统参数值
     *
     * @author itxinfei（心飞为你飞）
     */
    @GetMapping("/queryByCode")
    R<String> queryByCode(@RequestParam("code") String code);


}
