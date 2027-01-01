package com.itxinfei.callcenter.aster.service.line.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 线路供应商能力声明。
 * <p>
 * 这里描述的是“适配器目前能做什么”，不是“未来打算做什么”。未实现的能力必须为 false，
 * 管理端据此隐藏入口，避免把未接通的能力当成已交付功能。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Builder
@Schema(description = "线路供应商能力")
public class LineProviderCapabilities {

    @Schema(description = "底层协议，例如 sip、http-api")
    @Builder.Default
    private List<String> protocols = new ArrayList<>();

    @Schema(description = "是否支持呼入")
    private boolean inbound;

    @Schema(description = "是否支持呼出")
    private boolean outbound;

    @Schema(description = "是否支持 DID 号码绑定")
    private boolean did;

    @Schema(description = "是否支持号码开通")
    private boolean numberProvisioning;

    @Schema(description = "是否支持号码释放")
    private boolean numberRelease;

    @Schema(description = "是否支持线路实时状态")
    private boolean realtimeStatus;

    @Schema(description = "是否支持话单回传")
    private boolean cdr;

    @Schema(description = "是否支持录音文件")
    private boolean recording;

    @Schema(description = "是否支持用量查询")
    private boolean usage;
}
