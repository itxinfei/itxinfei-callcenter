package com.itxinfei.callcenter.system.vo;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.mybatisflex.annotation.Column;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import com.itxinfei.callcenter.platform.dbs.dictbind.annotation.Dict;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 字典列表视图对象（DEC-17：不得继承实体）。
 *
 * <p>原实现为 {@code DictVO extends CoreDict}，基类内部字段（tenantCode / createOrg /
 * createUser / updateUser / deleteTime）会随响应整包外泄。本类改为纯 POJO，只保留业务字段；
 * {@code createTime} 按 DEC-17 第十批白名单保留（前端字典项表单在用）。</p>
 *
 * <p>{@code params} 是<b>显式声明的字典翻译容器</b>（与 {@code DialogueAgentListVO} 同性质）：
 * 字典拦截器（{@code DictBindInterceptor}）只在 bean 存在 {@code params} 字段时才回填
 * {@code @Dict} 译文，前端 {@code useDictItemForm.ts} 依赖 {@code params.locale} 回显语言名。
 * 这不是基类内部字段，属有意保留。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class DictVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    private Long id;

    @Schema(description = "字典类型编码")
    private String dictTypeCode;

    @Schema(description = "字典编码")
    private String code;

    @Schema(description = "字典名称")
    private String name;

    @Schema(description = "语言类型 字典YYZL")
    @Dict(name = "YYZL")
    private String locale;

    @Schema(description = "是否停用")
    private Boolean isStop;

    @Schema(description = "备注")
    private String note;

    @Schema(description = "排序")
    private Integer sortNum;

    @Schema(description = "父级ID")
    private Long parentId;

    @Schema(description = "级别")
    private Integer dictLevel;

    @Schema(description = "父级字典名称")
    private String parentName;

    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    @Schema(description = "是否包含子节点")
    private Boolean hasChildren;

    @Schema(description = "创建时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime createTime;

    /**
     * 扩展参数/字典翻译（显式声明，非基类继承）
     */
    @Column(ignore = true)
    private Map<String, Object> params = new HashMap<>();

}
