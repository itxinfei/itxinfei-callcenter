package com.itxinfei.callcenter.aster.pojo.vo.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 模型连通性探测结果。
 * <p>
 * 只做网络层握手（解析域名 + TCP 建连），不发送业务报文、不回显 API Key，
 * 因此「可达」不等于「Key 与模型名一定正确」，页面文案要写清楚。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "模型连通性探测结果")
public class ModelProbeVO implements Serializable {

    @Schema(description = "模型ID")
    private Long id;

    @Schema(description = "模型名称")
    private String name;

    @Schema(description = "探测地址")
    private String url;

    @Schema(description = "解析出的主机")
    private String host;

    @Schema(description = "解析出的端口")
    private Integer port;

    @Schema(description = "是否可达")
    private Boolean reachable;

    @Schema(description = "域名解析耗时（毫秒），解析失败为 -1")
    private Long dnsMillis;

    @Schema(description = "TCP 建连耗时（毫秒），未建连为 -1")
    private Long connectMillis;

    @Schema(description = "结论说明")
    private String message;

    @Schema(description = "探测时间")
    private String checkedAt;
}
