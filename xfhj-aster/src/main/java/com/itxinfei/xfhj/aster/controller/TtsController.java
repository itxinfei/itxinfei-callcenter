package com.itxinfei.xfhj.aster.controller;

import com.itxinfei.xfhj.aster.dbs.entity.media.CallVoiceFileDO;
import com.itxinfei.xfhj.aster.pojo.vo.tts.TtsPregenResultVO;
import com.itxinfei.xfhj.aster.pojo.vo.tts.TtsPregenVO;
import com.itxinfei.xfhj.aster.service.support.TtsPregenService;
import com.itxinfei.xfhj.platform.controller.BaseController;
import com.itxinfei.xfhj.platform.rsp.R;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * TTS 预生成：文本提前合成音频入库，供 IVR 放音/排队音等场景直接引用文件。
 *
 * @author 心飞
 */
@Tag(name = "TTS 预生成")
@Validated
@RestController
@RequestMapping("/tts")
@RequiredArgsConstructor
public class TtsController extends BaseController {

    private final TtsPregenService ttsPregenService;

    @Operation(summary = "预生成一条语音文件", description = "文本经离线合成后封 wav 入库，返回语音库记录；流程节点可填 voice:<返回的ID> 引用")
    @PostMapping("/pregen")
    public R<CallVoiceFileDO> pregen(@Valid @RequestBody TtsPregenVO vo,
                                     @Parameter(description = "操作人用户ID") @RequestParam(required = false) Long operator) {
        return R.data(ttsPregenService.pregenerate(vo, operator));
    }

    @Operation(summary = "批量预生成语音文件", description = "逐条合成，单条失败不影响其它条目；一次最多 20 条")
    @PostMapping("/pregen/batch")
    public R<List<TtsPregenResultVO>> pregenBatch(
            @Valid @RequestBody List<@Valid TtsPregenVO> items,
            @Parameter(description = "操作人用户ID") @RequestParam(required = false) Long operator) {
        return R.data(ttsPregenService.pregenerateBatch(items, operator));
    }
}
