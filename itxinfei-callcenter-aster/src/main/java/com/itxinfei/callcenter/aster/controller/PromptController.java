package com.itxinfei.callcenter.aster.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import com.itxinfei.callcenter.aster.dbs.entity.prompt.AiPromptDO;
import com.itxinfei.callcenter.aster.pojo.vo.prompt.AiPromptListVO;
import com.itxinfei.callcenter.aster.pojo.vo.prompt.AiPromptQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.prompt.AiPromptVO;
import com.itxinfei.callcenter.aster.service.IAiPromptService;
import com.itxinfei.callcenter.common.validated.group.Validation;
import com.itxinfei.callcenter.platform.controller.BaseController;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.rsp.R;

/**
 * AI 提示词：意图识别、信息抽取、情绪识别、用户画像占位符分析等上下文提示词。
 * <p>
 * 全局配置（表内无租户字段），所有租户共用；运行期按 contextKey 实时查库，改完立即生效。
 *
 * @author itxinfei（心飞为你飞）
 */
@Tag(name = "AI 提示词")
@Validated
@RestController
@RequestMapping("/prompt")
@RequiredArgsConstructor
public class PromptController extends BaseController {

    private final IAiPromptService aiPromptService;

    @Operation(summary = "提示词分页", description = "支持按 contextKey、备注模糊筛选；列表只返回内容摘要")
    @GetMapping("/page")
    public R<Pg<AiPromptListVO>> page(AiPromptQueryVO query) {
        return R.data(aiPromptService.page(query));
    }

    @Operation(summary = "提示词详情", description = "含提示词全文，用于编辑回填")
    @GetMapping("/{id}")
    public R<AiPromptVO> detail(@Parameter(description = "提示词ID") @PathVariable("id") @NotNull Long id) {
        return R.data(aiPromptService.detail(id));
    }

    @Operation(summary = "新增提示词", description = "contextKey 全局唯一")
    @PostMapping
    public R<Boolean> save(@Validated(Validation.Create.class) @RequestBody AiPromptDO prompt) {
        return R.status(aiPromptService.create(prompt));
    }

    @Operation(summary = "编辑提示词")
    @PutMapping
    public R<Boolean> update(@Validated(Validation.Update.class) @RequestBody AiPromptDO prompt) {
        return R.status(aiPromptService.update(prompt));
    }

    @Operation(summary = "删除提示词", description = "删除后引用该 contextKey 的功能会取不到内容，请确认已无引用")
    @DeleteMapping("/{id}")
    public R<Boolean> remove(@Parameter(description = "提示词ID") @PathVariable("id") @NotNull Long id) {
        return R.status(aiPromptService.delete(id));
    }
}
