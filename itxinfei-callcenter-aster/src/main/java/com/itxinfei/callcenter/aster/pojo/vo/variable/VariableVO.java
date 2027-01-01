package com.itxinfei.callcenter.aster.pojo.vo.variable;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.itxinfei.callcenter.aster.constants.DictTypeConstants;
import com.itxinfei.callcenter.aster.pojo.dto.VariableInfoDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import com.itxinfei.callcenter.platform.dbs.dictbind.annotation.Dict;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 智能体变量详情出参。
 *
 * <p>DEC-17：{@code GET /agent-variable/{id}} 原来直接返回 {@code VariableDO}，基类内部字段一并外泄，
 * 且 {@code headers}/{@code forms} 会带出明文（可能含 {@code Authorization}）。本 VO 只保留编辑回填要用的字段，
 * 且 Service 在组装时对 headers/forms 的<b>值</b>做掩码（键保留），序列化形态不变。</p>
 *
 * <p>掩码回显口径与第一批模型 apiKey 一致：提交内容仍是掩码值即视为未修改，库内原值不动；
 * 要看明文只能整段重填。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "智能体变量详情")
public class VariableVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "变量ID")
    private Long id;

    @Schema(description = "名称")
    private String name;

    @Schema(description = "接口地址")
    private String url;

    @Schema(description = "请求方式")
    @Dict(name = DictTypeConstants.REQUEST_METHODE)
    private String method;

    @Schema(description = "请求头（值已掩码，仅供识别存在性与格式）")
    private Map<String, String> headers;

    @Schema(description = "请求参数（值已掩码，仅供识别存在性与格式）")
    private Map<String, Object> forms;

    @Schema(description = "变量信息（[{}] 结构固定：label/value/type）")
    private List<VariableInfoDTO> variableInfo;

    @Schema(description = "状态 （0：未启用 1：启用）")
    private Boolean status;

    @Schema(description = "创建时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime createTime;
}
