package com.itxinfei.callcenter.maxkb.controller;

import com.itxinfei.callcenter.maxkb.pojo.vo.SelectVO;
import com.itxinfei.callcenter.maxkb.service.IKnowledgeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.itxinfei.callcenter.platform.controller.BaseController;
import com.itxinfei.callcenter.platform.rsp.R;

import java.util.List;

/**
 * 知识库控制器
 *
 * @author itxinfei（心飞为你飞）
 */
@Tag(name = "知识库")
@RestController
@RequestMapping("/knowledge")
@RequiredArgsConstructor
public class KnowledgeController extends BaseController {

    private final IKnowledgeService knowledgeService;

    @GetMapping("select")
    @Operation(summary = "下拉列表")
    public R<List<SelectVO>> select() {
        return R.data(knowledgeService.select());
    }

}
