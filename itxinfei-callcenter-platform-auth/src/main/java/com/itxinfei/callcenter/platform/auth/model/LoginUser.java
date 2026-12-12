package com.itxinfei.callcenter.platform.auth.model;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 登录用户：替代 jpower 的 UserInfo。
 * tenantId 预留，当前固定 0；开启多租户后由登录流程写入。
 */
@Data
public class LoginUser implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 用户ID */
    private Long userId;

    /** 登录账号 */
    private String userName;

    /** 昵称 */
    private String nickName;

    /** 部门ID */
    private Long deptId;

    /** 租户ID，预留位，单租户固定 0 */
    private Long tenantId = 0L;

    /** Sa-Token 下发的令牌 */
    private String token;

    /** 登录时间（毫秒） */
    private Long loginTime;

    /** 过期时间（毫秒） */
    private Long expireTime;

    /** 菜单权限标识 */
    private List<String> permissions = new ArrayList<>();

    /** 角色标识 */
    private List<String> roles = new ArrayList<>();

    /**
     * Sa-Token 的 loginId。
     * 单租户阶段直接使用用户ID；开启多租户后改为 userId + "-" + tenantId，登录态格式只在一处产生。
     */
    public String loginId() {
        return String.valueOf(userId);
    }
}
