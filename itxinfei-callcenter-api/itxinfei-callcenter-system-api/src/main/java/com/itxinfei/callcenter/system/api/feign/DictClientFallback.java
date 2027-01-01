package com.itxinfei.callcenter.system.api.feign;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.platform.rsp.R;

/**
 * 字典Fallback
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
public class DictClientFallback implements FallbackFactory<DictClient> {

	@Override
	public DictClient create(Throwable cause) {
		return dictTypeCode -> {
			log.error("查询字典失败", cause);
			return R.fail("查询失败");
		};
	}
}
