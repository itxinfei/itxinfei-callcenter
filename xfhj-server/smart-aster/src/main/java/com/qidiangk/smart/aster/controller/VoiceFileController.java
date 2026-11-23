package com.qidiangk.smart.aster.controller;

import com.qidiangk.smart.aster.dbs.entity.media.CallVoiceFileDO;
import com.qidiangk.smart.aster.pojo.vo.media.VoiceFileQueryVO;
import com.qidiangk.smart.aster.service.ICallVoiceFileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import top.jpower.core.boot.controller.BaseController;
import top.jpower.core.util.rsp.Pg;
import top.jpower.core.util.rsp.R;

import java.util.List;

/**
 * 语音文件管理
 *
 * @author 心飞
 */
@Tag(name = "语音文件管理")
@Validated
@RestController
@RequestMapping("/voice")
@RequiredArgsConstructor
public class VoiceFileController extends BaseController {

    private final ICallVoiceFileService callVoiceFileService;

    @Operation(summary = "语音文件分页")
    @GetMapping("/page")
    public R<Pg<CallVoiceFileDO>> page(VoiceFileQueryVO query) {
        return R.data(callVoiceFileService.page(query));
    }

    @Operation(summary = "启用中的语音文件列表", description = "可按用途过滤，供排队音/转坐席音/IVR 放音选择")
    @GetMapping("/list")
    public R<List<CallVoiceFileDO>> list(@Parameter(description = "用途 0:通用 1:排队音 2:转坐席音 3:IVR 放音，缺省取全部")
                                         @RequestParam(value = "purpose", required = false) Integer purpose) {
        return R.data(callVoiceFileService.listEnabled(purpose));
    }

    @Operation(summary = "语音文件详情")
    @GetMapping("/{id}")
    public R<CallVoiceFileDO> detail(@Parameter(description = "语音文件ID") @PathVariable("id") @NotNull Long id) {
        return R.data(callVoiceFileService.getById(id));
    }

    @Operation(summary = "新增语音文件")
    @PostMapping
    public R<Boolean> save(@Valid @RequestBody CallVoiceFileDO voiceFile) {
        return R.status(callVoiceFileService.create(voiceFile));
    }

    @Operation(summary = "编辑语音文件")
    @PutMapping
    public R<Boolean> update(@Valid @RequestBody CallVoiceFileDO voiceFile) {
        return R.status(callVoiceFileService.updateVoiceFile(voiceFile));
    }

    @Operation(summary = "删除语音文件")
    @DeleteMapping("/{id}")
    public R<Boolean> remove(@Parameter(description = "语音文件ID") @PathVariable("id") @NotNull Long id) {
        return R.status(callVoiceFileService.delete(id));
    }

    @Operation(summary = "启用/停用语音文件")
    @PostMapping("/{id}/enabled")
    public R<Boolean> changeEnabled(@Parameter(description = "语音文件ID") @PathVariable("id") @NotNull Long id,
                                    @Parameter(description = "是否启用") @RequestParam("enabled") @NotNull Boolean enabled) {
        return R.status(callVoiceFileService.changeEnabled(id, enabled));
    }
}
