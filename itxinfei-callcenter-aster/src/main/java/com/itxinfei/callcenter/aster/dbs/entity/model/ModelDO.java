package com.itxinfei.callcenter.aster.dbs.entity.model;

import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import com.itxinfei.callcenter.aster.constants.DictTypeConstants;
import com.itxinfei.callcenter.aster.support.crypto.ApiKeyTypeHandler;
import com.itxinfei.callcenter.common.validated.group.Validation;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.itxinfei.callcenter.platform.dbs.dictbind.annotation.Dict;
import com.itxinfei.callcenter.platform.dbs.entity.TenantEntity;

import java.math.BigDecimal;

/**
 * 模型
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_model")
@EqualsAndHashCode(callSuper = true)
public class ModelDO extends TenantEntity {

    /**
     * ID
     */
    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @NotNull(groups = Validation.Update.class, message = "模型ID 不能为空")
    @Schema(description = "模型ID")
    private Long id;
    /**
     * 模型名称
     */
    @Schema(description = "模型名称")
    @NotBlank(groups = {Validation.Create.class, Validation.Update.class}, message = "模型名称 不能为空")
    private String name;
    /**
     * 厂商 字典：MODEL_PROVIDER
     */
    @Schema(description = "厂商")
    @Dict(name = DictTypeConstants.MODEL_PROVIDER)
    @NotBlank(groups = {Validation.Create.class, Validation.Update.class}, message = "厂商 不能为空")
    private String provider;
    /**
     * 模型类型 字典：MODEL_TYPE
     */
    @Schema(description = "模型类型")
    @Dict(name = DictTypeConstants.MODEL_TYPE)
    @NotNull(groups = {Validation.Create.class, Validation.Update.class}, message = "模型类型 不能为空")
    private Integer type;
    /**
     * 接入协议 字典：MODEL_PROTOCOL
     * <p>
     * 决定运行期用哪个实现去连模型，与本字段解耦的厂商/地址/密钥仍全部走后台配置：
     * <ul>
     *   <li>{@code openai-realtime}：OpenAI Realtime 事件流（百炼 Omni、vLLM-omni、OpenAI 实时）</li>
     *   <li>{@code openai-chat}：OpenAI 兼容 chat/completions（多数文本大模型）</li>
     *   <li>{@code volc-realtime} / {@code iflytek-ws}：厂商私有实时语音协议</li>
     *   <li>{@code cascaded}：ASR、LLM、TTS 三段分开组合</li>
     * </ul>
     * 为空时按 {@code openai-realtime} 处理，兼容存量数据。
     * </p>
     */
    @Schema(description = "接入协议")
    @Dict(name = DictTypeConstants.MODEL_PROTOCOL)
    private String protocol;
    /**
     * 模型名
     */
    @Schema(description = "模型名")
    @NotBlank(groups = {Validation.Create.class, Validation.Update.class}, message = "模型名 不能为空")
    private String model;
    /**
     * 模型地址
     */
    @Schema(description = "模型地址")
    @NotBlank(groups = {Validation.Create.class, Validation.Update.class}, message = "模型地址 不能为空")
    private String url;
    /**
     * 模型KEY，落库自动加密（enc:v1: 前缀），读取自动解密；存量明文按原值兼容
     */
    @Schema(description = "模型KEY")
    @NotBlank(groups = Validation.Create.class, message = "模型KEY 不能为空")
    @Column(typeHandler = ApiKeyTypeHandler.class)
    private String apiKey;

    /**
     * 单通电话时长上限（秒）
     * <p>
     * NULL 表示继承智能体 {@code modelParams.maxCallSeconds}，再缺省走代码默认 300；
     * {@code 0} 表示明确不限（自建/内网模型才这么填）。到点由会话侧"顺延挂机"礼貌结束。
     * </p>
     */
    @Schema(description = "单通时长上限（秒），null 继承，0 不限")
    private Integer maxCallSeconds;

    /**
     * 单日累计时长上限（秒）
     * <p>
     * NULL 表示继承智能体配置或默认 1800；{@code 0} 表示不限。
     * 到点后新来电直接拒接，不建立模型连接（零计费）。
     * </p>
     */
    @Schema(description = "单日额度上限（秒），null 继承，0 不限")
    private Integer maxDailySeconds;

    /**
     * 输入 token 单价（元 / 千 token）
     * <p>
     * 用于通话结束算单通成本。厂商价格随时调整，所以按模型存一份，后台可改；
     * 0 表示未配置，前端展示「未配置单价」而不是算成 0 元。
     * </p>
     */
    @Schema(description = "输入 token 千 token 单价（元）")
    @Column("prompt_price_per_1k")
    private BigDecimal promptPricePer1k;

    /**
     * 输出 token 单价（元 / 千 token）
     */
    @Schema(description = "输出 token 千 token 单价（元）")
    @Column("completion_price_per_1k")
    private BigDecimal completionPricePer1k;

}
