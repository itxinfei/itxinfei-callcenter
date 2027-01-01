package com.itxinfei.callcenter.system.api.feign;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import com.itxinfei.callcenter.common.constants.AppConstant;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.system.api.dto.SelectDTO;

import java.util.List;

/**
 * system服务字典Feign客户端
 *
 * @author itxinfei（心飞为你飞）
 */
@FeignClient(value = AppConstant.ITXINFEI_CALLCENTER_SYSTEM, fallbackFactory = DictClientFallback.class, path = "feign/core/dict")
public interface DictClient {

    /**
     * 根据dictTypeCode查询字典
     *
     * @author itxinfei（心飞为你飞）
     */
    @GetMapping("/queryDictByType")
    R<List<SelectDTO>> queryDictByType(@RequestParam("dictTypeCode") String dictTypeCode);
}
