package com.itxinfei.callcenter.user.pojo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 岗位列表出参。
 *
 * <p>DEC-17：控制器不得裸返实体，<b>出参 VO 也不得继承实体</b>——继承会把基类内部口径
 * （tenantCode / createOrg / updateUser / updateTime / deleteTime / params）整包带进响应。
 * 这里只声明列表页与选择框在用的字段。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class PostVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    private Long id;

    @Schema(description = "岗位名称")
    private String name;

    @Schema(description = "岗位编码")
    private String code;

    @Schema(description = "岗位类型 字典：POST_TYPE")
    private Integer type;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "岗位描述")
    private String describe;

    @Schema(description = "上岗条件")
    private String condition;

    @Schema(description = "是否启用")
    private Boolean status;

    @Schema(description = "岗位人数")
    private Long userNum;

}
