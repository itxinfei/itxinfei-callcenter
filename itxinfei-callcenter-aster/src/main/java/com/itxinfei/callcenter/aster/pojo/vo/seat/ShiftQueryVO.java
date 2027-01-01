package com.itxinfei.callcenter.aster.pojo.vo.seat;

import lombok.Data;

/**
 * 班次分页查询条件。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class ShiftQueryVO {

    /** 班次名称，模糊匹配 */
    private String name;

    /** 是否启用；为空表示不限 */
    private Boolean enabled;

    private Integer pageNum = 1;

    private Integer pageSize = 20;
}
