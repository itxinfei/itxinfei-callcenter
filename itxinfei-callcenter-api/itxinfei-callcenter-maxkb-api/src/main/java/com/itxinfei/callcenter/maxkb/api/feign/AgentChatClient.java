package com.itxinfei.callcenter.maxkb.api.feign;

import com.itxinfei.callcenter.common.constants.AppConstant;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import com.itxinfei.callcenter.platform.rsp.R;

import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;

/**
 * MAXKB 聊天客户端
 * 
 * @author itxinfei（心飞为你飞）
 **/
@FeignClient(value = AppConstant.ITXINFEI_CALLCENTER_SMART_MAXKB, path = "/feign/chat")
public interface AgentChatClient {

    /**
     * 智能体对话
     *
     * @param id     智能体ID
     * @param issue  问题
     * @param reChat 是否重新开始对话
     * @return 回复内容
     * @author itxinfei（心飞为你飞）
     **/
    @GetMapping(value = "/message", produces=APPLICATION_JSON_VALUE)
    R<String> message(@RequestParam("phone") String phone,
                      @RequestParam("id") String id,
                      @RequestParam("issue") String issue,
                      @RequestParam("reChat") Boolean reChat);

}