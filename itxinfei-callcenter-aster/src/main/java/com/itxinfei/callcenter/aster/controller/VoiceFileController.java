package com.itxinfei.callcenter.aster.controller;

import com.itxinfei.callcenter.aster.dbs.entity.media.CallVoiceFileDO;
import com.itxinfei.callcenter.aster.pojo.vo.media.VoiceDispatchVO;
import com.itxinfei.callcenter.aster.pojo.vo.media.VoiceFileQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.media.VoiceFileVO;
import com.itxinfei.callcenter.aster.service.ICallVoiceFileService;
import com.itxinfei.callcenter.resource.api.feign.FileClient;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import com.itxinfei.callcenter.platform.controller.BaseController;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.resource.api.dto.FileDTO;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import java.util.List;

/**
 * 语音文件管理
 *
 * @author itxinfei（心飞为你飞）
 */
@Tag(name = "语音文件管理")
@Validated
@RestController
@RequestMapping("/voice")
@RequiredArgsConstructor
public class VoiceFileController extends BaseController {

    private final ICallVoiceFileService callVoiceFileService;
    private final FileClient fileClient;

    @Operation(summary = "语音文件分页")
    @GetMapping("/page")
    public R<Pg<VoiceFileVO>> page(VoiceFileQueryVO query) {
        return R.data(callVoiceFileService.page(query));
    }

    @Operation(summary = "启用中的语音文件列表", description = "可按用途过滤，供排队音/转坐席音/IVR 放音选择")
    @GetMapping("/list")
    public R<List<VoiceFileVO>> list(@Parameter(description = "用途 0:通用 1:排队音 2:转坐席音 3:IVR 放音，缺省取全部")
                                         @RequestParam(value = "purpose", required = false) Integer purpose) {
        return R.data(callVoiceFileService.listEnabled(purpose));
    }

    @Operation(summary = "语音下发清单", description = "PBX 侧拉取脚本用：返回启用语音的外链与落地路径，逐条失败不中断整个清单")
    @GetMapping("/dispatch")
    public R<List<VoiceDispatchVO>> dispatch() {
        List<VoiceFileVO> files = callVoiceFileService.listEnabled(null);
        List<VoiceDispatchVO> result = new java.util.ArrayList<>();
        for (VoiceFileVO file : files) {
            VoiceDispatchVO item = new VoiceDispatchVO();
            item.setVoiceId(file.getId());
            item.setName(file.getName());
            item.setPurpose(file.getPurpose() == null ? null : file.getPurpose().getValue());
            item.setFormat(file.getFormat());
            item.setFileId(file.getFileId());
            String ext = file.getFormat() == null ? "" : file.getFormat().trim().toLowerCase();
            // Asterisk 播放时不带扩展名，用 fileId 当文件名，避免中文名在不同系统上编码不一致
            item.setTargetPath("/data/voice/" + file.getFileId() + (ext.isEmpty() ? "" : "." + ext));
            try {
                R<String> url = fileClient.fileUrl(file.getFileId());
                if (url.isStatus()) {
                    item.setUrl(url.getData());
                } else {
                    item.setError("取外链失败：" + url.getMessage());
                }
            } catch (Exception e) {
                // 资源服务没起来时不能让整份清单 500——PBX 侧按 error 项跳过即可
                item.setError("取外链异常：" + e.getMessage());
            }
            result.add(item);
        }
        return R.data(result);
    }

    @Operation(summary = "语音文件详情")
    @GetMapping("/{id}")
    public R<VoiceFileVO> detail(@Parameter(description = "语音文件ID") @PathVariable("id") @NotNull Long id) {
        return R.data(callVoiceFileService.detail(id));
    }

    @Operation(summary = "语音文件内容", description = "按语音文件记录取音频字节；归属校验在服务端，前端不再直连文件服务")
    @GetMapping(value = "/{id}/content", produces = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    public void content(@Parameter(description = "语音文件ID") @PathVariable("id") @NotNull Long id,
                        HttpServletResponse response) throws IOException {
        VoiceFileVO file = callVoiceFileService.detail(id);
        CallcenterAssert.notNull(file, CallcenterError.NotFind, "语音文件不存在");
        Long fileId = file.getFileId();
        CallcenterAssert.notNull(fileId, CallcenterError.NotFind, "该语音未入库音频");
        R<FileDTO> r = fileClient.getFileDetail(fileId);
        CallcenterAssert.isTrue(r != null && r.isStatus() && r.getData() != null
                        && r.getData().getContent() != null && r.getData().getContent().length > 0,
                CallcenterError.NotFind, "音频内容为空");
        FileDTO audio = r.getData();
        String name = Fc.isBlank(audio.getName()) ? ("voice-" + fileId) : audio.getName();
        // 批 80：MIME 推断与 CDR 录音端点同口径（wav / mp3 / ogg / m4a）
        String ext = audio.getFileType() == null ? "" : audio.getFileType().trim().toLowerCase();
        String contentType = switch (ext) {
            case "wav" -> "audio/wav";
            case "mp3" -> "audio/mpeg";
            case "ogg", "oga" -> "audio/ogg";
            case "m4a" -> "audio/mp4";
            default -> MediaType.APPLICATION_OCTET_STREAM_VALUE;
        };
        response.setContentType(contentType);
        response.setHeader("Content-Disposition", "inline; filename*=UTF-8''"
                + URLEncoder.encode(name, StandardCharsets.UTF_8).replace("+", "%20"));
        response.setContentLength(audio.getContent().length);
        response.getOutputStream().write(audio.getContent());
        response.flushBuffer();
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
