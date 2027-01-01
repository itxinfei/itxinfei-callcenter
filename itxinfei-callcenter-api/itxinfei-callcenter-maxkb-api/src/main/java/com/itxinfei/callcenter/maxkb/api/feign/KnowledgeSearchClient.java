package com.itxinfei.callcenter.maxkb.api.feign;

import com.itxinfei.callcenter.common.constants.AppConstant;
import com.itxinfei.callcenter.maxkb.api.feign.dto.KbHitTestDTO;
import com.itxinfei.callcenter.maxkb.api.feign.dto.KbParagraphVO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import com.itxinfei.callcenter.platform.rsp.R;

import java.util.List;

import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;

/**
 * MAXKB 知识库检索客户端（命中测试 hit_test：只检索不生成）
 *
 * @author itxinfei（心飞为你飞）
 */
@FeignClient(value = AppConstant.ITXINFEI_CALLCENTER_SMART_MAXKB, path = "/feign/knowledge")
public interface KnowledgeSearchClient {

    /**
     * 知识库命中测试(hit_test)：只检索不生成，返回命中段落（按 similarity 降序）
     *
     * @param req 检索请求
     * @return 命中段落列表
     */
    @PostMapping(value = "/hitTest", produces = APPLICATION_JSON_VALUE)
    R<List<KbParagraphVO>> hitTest(@RequestBody KbHitTestDTO req);
}
