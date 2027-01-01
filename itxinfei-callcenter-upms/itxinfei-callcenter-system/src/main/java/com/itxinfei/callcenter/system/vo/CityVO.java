package com.itxinfei.callcenter.system.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import com.itxinfei.callcenter.platform.dbs.dictbind.annotation.Dict;

import java.io.Serial;
import java.io.Serializable;

/**
 * 城市视图对象（DEC-17：不得继承实体）。
 *
 * <p>原实现为 {@code CityVO extends CoreCity}，基类内部字段（createOrg / createUser /
 * updateUser / deleteTime / params）会随响应整包外泄。本类改为纯 POJO，只保留业务字段。</p>
 *
 * <p>由 {@code CoreCityDao#get} 从实体按同名属性拷贝生成，字段名与实体保持一致。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class CityVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    private Long id;

    @Schema(description = "编码")
    private String code;

    @Schema(description = "父级编码")
    private String pcode;

    @Schema(description = "城市区号")
    private String cityCode;

    @Schema(description = "名称")
    private String name;

    @Schema(description = "全称")
    private String fullname;

    @Schema(description = "级别")
    private Integer rankd;

    @Schema(description = "经度")
    private Double lng;

    @Schema(description = "纬度")
    private Double lat;

    @Schema(description = "国家编码")
    private String countryCode;

    @Schema(description = "城市类型 字典CITY_TYPE")
    @Dict(name = "CITY_TYPE")
    private String cityType;

    @Schema(description = "备注")
    private String note;

    @Schema(description = "排序")
    private Integer sortNum;

    @Schema(description = "上级地区")
    private String pname;

    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    @Schema(description = "是否包含子节点")
    private Boolean hasChildren;

}
