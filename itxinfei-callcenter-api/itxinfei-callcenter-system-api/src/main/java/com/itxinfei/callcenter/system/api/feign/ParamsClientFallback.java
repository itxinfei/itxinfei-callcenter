package com.itxinfei.callcenter.system.api.feign;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.platform.rsp.R;

/**
 * 系统参数Fallback
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
public class ParamsClientFallback implements ParamsClient {

    @Override
    public R<String> queryByCode(String code) {
        return R.fail("查询失败");
    }

}
