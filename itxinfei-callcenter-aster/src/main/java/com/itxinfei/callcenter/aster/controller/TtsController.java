package com.itxinfei.callcenter.aster.controller;

import com.itxinfei.callcenter.aster.dbs.entity.media.CallVoiceFileDO;
import com.itxinfei.callcenter.aster.pojo.vo.media.VoiceFileVO;
import com.itxinfei.callcenter.aster.pojo.vo.tts.TtsPregenTaskVO;
import com.itxinfei.callcenter.aster.pojo.vo.tts.TtsPregenVO;
import com.itxinfei.callcenter.aster.service.support.TtsPregenService;
import com.itxinfei.callcenter.aster.service.support.TtsPregenTaskService;
import com.itxinfei.callcenter.platform.auth.utils.ShieldUtil;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.controller.BaseController;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.platform.util.Fc;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * TTS 预生成：文本提前合成音频入库，供 IVR 放音/排队音等场景直接引用文件。
 *
 * <p>单条走同步接口；批量走异步批次（提交即返回任务ID，进度/失败明细/重试查批次接口）。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Tag(name = "TTS 预生成")
@Validated
@RestController
@RequestMapping("/tts")
@RequiredArgsConstructor
public class TtsController extends BaseController {

    private final TtsPregenService ttsPregenService;
    private final TtsPregenTaskService ttsPregenTaskService;

    @Operation(summary = "预生成一条语音文件", description = "文本经离线合成后封 wav 入库，返回语音库记录；流程节点可填 voice:<返回的ID> 引用")
    @PostMapping("/pregen")
    public R<VoiceFileVO> pregen(@Valid @RequestBody TtsPregenVO vo) {
        // DEC-17：入库后仍只把 VO 交给前端，基类内部字段不外泄（TtsPregenService 内部继续用实体）
        return R.data(toVO(ttsPregenService.pregenerate(vo, currentOperator())));
    }

    @Operation(summary = "批量预生成语音文件", description = "提交后立即返回批次ID，合成在后台线程池执行；一次最多 20 条。进度用 /pregen/task/{id} 查询")
    @PostMapping("/pregen/batch")
    public R<Long> pregenBatch(
            @Valid @RequestBody List<@Valid TtsPregenVO> items) {
        return R.data(ttsPregenTaskService.submit(items, currentOperator()));
    }

    @Operation(summary = "查询批量预生成进度", description = "批次头计数 + 每条明细的状态/结果/失败原因")
    @GetMapping("/pregen/task/{id}")
    public R<TtsPregenTaskVO> pregenTask(@PathVariable("id") Long id) {
        return R.data(ttsPregenTaskService.getTask(id));
    }

    @Operation(summary = "重试批次内失败条目", description = "只重跑失败项，已成功的不动；重试后按批次状态机继续推进")
    @PostMapping("/pregen/task/{id}/retry-failed")
    public R<Boolean> retryFailed(@PathVariable("id") Long id) {
        ttsPregenTaskService.retryFailed(id, currentOperator());
        return R.data(Boolean.TRUE);
    }

    /**
     * 当前登录用户 ID；未登录直接拒绝，避免任务/明细的 operator 被参数伪造。
     */
    private Long currentOperator() {
        Long userId = ShieldUtil.getUserId();
        // D-T12-02：登录态缺失统一 CallcenterError.Auth（401），与 PlatformTenantServiceImpl 同口径
        CallcenterAssert.notNull(userId, CallcenterError.Auth, "用户未登录");
        return userId;
    }

    /**
     * DEC-17：TTS 预生成返回的语音库记录改走 {@link VoiceFileVO}，与 {@code /voice/*} 同口径。
     */
    private VoiceFileVO toVO(CallVoiceFileDO voiceFile) {
        if (voiceFile == null) {
            return null;
        }
        VoiceFileVO vo = new VoiceFileVO();
        BeanUtils.copyProperties(voiceFile, vo);
        return vo;
    }
}
