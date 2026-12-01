package com.qidiangk.xfhj.platform.auth.user;

import com.qidiangk.xfhj.platform.auth.utils.constant.RoleConstant;
import com.qidiangk.xfhj.platform.auth.dto.UserInfo;
import com.qidiangk.xfhj.platform.auth.utils.ShieldUtil;
import com.qidiangk.xfhj.platform.auth.utils.LoginUserContext;
import com.qidiangk.xfhj.platform.util.user.UserConfig;
import com.qidiangk.xfhj.platform.util.user.model.UserDto;
import com.qidiangk.xfhj.platform.util.BeanUtil;
import com.qidiangk.xfhj.platform.util.Fc;

import java.util.Optional;

/**
 * 默认的返回用户信息
 *
 * @author mr.g
 */
public class DefaultUserConfig implements UserConfig {

    @Override
    public UserDto queryUser() {
        UserInfo userInfo = Optional.ofNullable(LoginUserContext.get()).orElse(new UserInfo());
        UserDto userDto = BeanUtil.copyProperties(userInfo, UserDto.class);
        userDto.setRoot(Fc.contains(userInfo.getRoleIds(), RoleConstant.ROOT_ID));
        userDto.setTenantCode(ShieldUtil.getTenantCode());
        return userDto;
    }

}
