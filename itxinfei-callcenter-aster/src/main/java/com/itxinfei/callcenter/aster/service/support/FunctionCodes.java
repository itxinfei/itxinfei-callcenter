package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.platform.auth.utils.ShieldUtil;
import com.itxinfei.callcenter.platform.util.Fc;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 功能码判定（按钮级权限，C4 等多处共用）。
 *
 * <p>口径与网关 URL 鉴权同源：功能点存在 {@code tb_core_function.code}，
 * 按「客户端 + 角色」关联查询。超管直接放行，与网关 {@code ROOT_ID} 口径一致；
 * 取不到角色/客户端、或 system 服务不可用时一律返回 false——明文号码、CDR 导出
 * 这类权限，宁可拒不可放。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Service
@RequiredArgsConstructor
public class FunctionCodes {

    /** 通话记录号码明文查看（分页/详情） */
    public static final String CDR_PHONE_PLAIN = "cdr:phone:plain";
    /** 通话记录导出 */
    public static final String CDR_EXPORT = "cdr:export";

    private final FunctionCodeProvider functionCodeProvider;

    /**
     * 当前用户是否持有指定功能码；无登录上下文（定时任务等）一律 false。
     */
    public boolean has(String code) {
        if (ShieldUtil.isRoot()) {
            return true;
        }
        if (Fc.isBlank(code)) {
            return false;
        }
        List<Long> roleIds = ShieldUtil.getUserRole();
        String clientCode = ShieldUtil.getClientCode();
        if (Fc.isEmpty(roleIds) || Fc.isBlank(clientCode)) {
            return false;
        }
        try {
            return functionCodeProvider.listByRole(roleIds, clientCode).contains(code);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 能否看到完整号码（分页/详情）。
     */
    public boolean canPlainPhone() {
        return has(CDR_PHONE_PLAIN);
    }

    /**
     * 能否导出通话记录。
     */
    public boolean canExport() {
        return has(CDR_EXPORT);
    }
}
