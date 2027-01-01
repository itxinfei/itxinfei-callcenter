package com.itxinfei.callcenter.common.constants;

import com.itxinfei.callcenter.common.enums.YN01Enum;

/**
 * 系统默认值常量
 *
 * @author itxinfei（心飞为你飞）
 */
public interface DefaultValConstants {

    /** 用户默认密码。仅本地/测试环境的初始账号使用，生产必须改密；这里的优先级最低 **/
    String DEFAULT_USER_PASSWORD = "123456";
    /** 用户默认是否激活。这里的优先级最低 **/
    Integer DEFAULT_USER_ACTIVATION = YN01Enum.N.getValue();

}
