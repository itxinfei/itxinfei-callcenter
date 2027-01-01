package com.itxinfei.callcenter.maxkb.client.po;

import lombok.Data;

import java.util.List;

/**
 * 分页实体
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class PageVO<T> {

    private Integer total;
    private Integer current;
    private Integer size;
    private List<T> records;

}
