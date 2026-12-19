package com.itxinfei.callcenter.system.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;
import com.itxinfei.callcenter.system.dbs.entity.function.CoreFunction;

/**
 * 菜单返回视图
 * 
 * @author itxinfei
 */
@Data
public class FunctionVO extends CoreFunction {

    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private Boolean hasChildren;

}
