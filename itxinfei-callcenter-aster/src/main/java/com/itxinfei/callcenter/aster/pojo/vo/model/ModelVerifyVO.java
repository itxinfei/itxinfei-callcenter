package com.itxinfei.callcenter.aster.pojo.vo.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 模型接入检测结果（分层报告）
 * <p>
 * 和老的"TCP 可达"探测不同，这里把一次检测拆成四段，每段独立给结论：
 * <ol>
 *   <li><b>dns</b> 域名解析 —— 解析不出来，后面全是白搭；</li>
 *   <li><b>tcp</b> 建连 —— 端口通不通，是否被防火墙/白名单拦了；</li>
 *   <li><b>auth</b> Key 鉴权 —— 真发一次鉴权请求（OpenAI 兼容走 {@code /models}，火山走 WS 握手），
 *       区分"Key 错"和"路径错"；</li>
 *   <li><b>model</b> 模型名 —— 有列表接口就精确比对，没有就把已知可用项列出来。</li>
 * </ol>
 * 每段的 {@code ok} 允许为 {@code null}，表示<b>该协议下无法校验</b>（例如级联模式的语音段），
 * 页面要显示成"跳过"而不是"失败"，避免误判。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "模型接入检测结果")
public class ModelVerifyVO implements Serializable {

    @Schema(description = "模型ID")
    private Long id;

    @Schema(description = "模型名称")
    private String name;

    @Schema(description = "厂商")
    private String provider;

    @Schema(description = "接入协议")
    private String protocol;

    @Schema(description = "模型标识")
    private String model;

    @Schema(description = "模型地址")
    private String url;

    @Schema(description = "解析出的主机")
    private String host;

    @Schema(description = "解析出的端口")
    private Integer port;

    @Schema(description = "四段检测结果（顺序即页面展示顺序）")
    private List<CheckStep> steps = new ArrayList<>();

    @Schema(description = "总体结论")
    private String conclusion;

    @Schema(description = "是否可用（网络不通 / Key 无效 / 模型名错 时 false；跳过不算失败）")
    private Boolean healthy;

    @Schema(description = "下一步建议")
    private String advice;

    @Schema(description = "检测时间")
    private String checkedAt;

    /**
     * 单段检测结果
     */
    @Data
    @Schema(description = "单段检测结果")
    public static class CheckStep implements Serializable {

        @Schema(description = "阶段标识：dns/tcp/auth/model")
        private String code;

        @Schema(description = "阶段名称")
        private String title;

        @Schema(description = "是否通过；null 表示本协议下无法校验（页面显示为跳过）")
        private Boolean ok;

        @Schema(description = "耗时（毫秒），不适用为 -1")
        private Long millis;

        @Schema(description = "说明")
        private String detail;

        public CheckStep() {
        }

        public CheckStep(String code, String title, Boolean ok, Long millis, String detail) {
            this.code = code;
            this.title = title;
            this.ok = ok;
            this.millis = millis;
            this.detail = detail;
        }
    }
}
