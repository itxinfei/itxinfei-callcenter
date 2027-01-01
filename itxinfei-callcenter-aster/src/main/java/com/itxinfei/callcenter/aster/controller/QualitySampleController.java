package com.itxinfei.callcenter.aster.controller;

import com.itxinfei.callcenter.aster.pojo.vo.quality.QualitySampleVO;
import com.itxinfei.callcenter.aster.pojo.vo.quality.SampleItemVO;
import com.itxinfei.callcenter.aster.pojo.vo.quality.SampleQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.quality.SampleSaveVO;
import com.itxinfei.callcenter.aster.pojo.vo.quality.ReviewVO;
import com.itxinfei.callcenter.aster.service.IQualitySampleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.itxinfei.callcenter.platform.controller.BaseController;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.rsp.R;

/**
 * 质检抽检与复核：按比例抽通话、自动质检、人工复核改分
 *
 * @author itxinfei（心飞为你飞）
 */
@Tag(name = "质检抽检")
@Validated
@RestController
@RequestMapping("/quality/sample")
@RequiredArgsConstructor
public class QualitySampleController extends BaseController {

    private final IQualitySampleService qualitySampleService;

    @Operation(summary = "创建抽检任务", description = "只登记不执行，执行走 /{id}/run")
    @PostMapping
    public R<Boolean> create(@RequestBody @Validated SampleSaveVO vo) {
        return R.data(qualitySampleService.create(vo));
    }

    @Operation(summary = "执行抽检", description = "按时间范围随机抽取已接通且未质检的通话并逐条自动质检；一条失败不影响整批")
    @PostMapping("/{id}/run")
    public R<Void> run(@PathVariable Long id) {
        qualitySampleService.run(id);
        return R.status(true);
    }

    @Operation(summary = "任务分页")
    @GetMapping("/page")
    public R<Pg<QualitySampleVO>> page(SampleQueryVO query) {
        return R.data(qualitySampleService.page(query));
    }

    @Operation(summary = "抽检明细分页", description = "带号码、分数与复核状态")
    @GetMapping("/{sampleId}/items")
    public R<Pg<SampleItemVO>> items(@PathVariable Long sampleId) {
        return R.data(qualitySampleService.items(sampleId));
    }

    @Operation(summary = "复核", description = "改分并回写质检记录，明细标记已复核")
    @PostMapping("/item/{itemId}/review")
    public R<Void> review(@PathVariable Long itemId, @RequestBody @Validated ReviewVO vo) {
        qualitySampleService.review(itemId, vo);
        return R.status(true);
    }

    @Operation(summary = "删除抽检任务", description = "明细一并清除")
    @DeleteMapping("/{id}")
    public R<Boolean> delete(@PathVariable Long id) {
        return R.data(qualitySampleService.delete(id));
    }
}
