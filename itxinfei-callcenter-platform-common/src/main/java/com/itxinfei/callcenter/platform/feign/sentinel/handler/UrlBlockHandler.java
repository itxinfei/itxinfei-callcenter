package com.itxinfei.callcenter.platform.feign.sentinel.handler;

import com.alibaba.csp.sentinel.adapter.spring.webmvc_v6x.callback.BlockExceptionHandler;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import tools.jackson.databind.json.JsonMapper;
import com.itxinfei.callcenter.platform.feign.sentinel.utils.ErrorMsg;
import com.itxinfei.callcenter.platform.constants.StringPool;

/**
 * 限流降级后出返回结果
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
public class UrlBlockHandler implements BlockExceptionHandler {
    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, String resourceName, BlockException ex) throws Exception {
        log.error("sentinel 降级 资源名称{}", resourceName, ex);

        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setCharacterEncoding(StringPool.UTF_8);
        response.setHeader("Content-Type", MediaType.APPLICATION_JSON_VALUE);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        JsonMapper.builder().build().writeValue(response.getWriter(), ErrorMsg.blockException(ex));
    }
}
