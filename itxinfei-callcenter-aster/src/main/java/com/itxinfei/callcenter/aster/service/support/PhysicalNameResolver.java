package com.itxinfei.callcenter.aster.service.support;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.regex.Pattern;

/**
 * Asterisk 物理命名解析。
 * <p>
 * 业务侧使用租户内逻辑名称（如分机 {@code 1001}、队列 {@code sales}），Asterisk 侧要求
 * {@code ps_endpoints.id}、{@code queues.name} 全局唯一。默认租户 {@code 000000} 保留历史命名，
 * 其他租户统一使用 {@code t{tenantCode}_} 前缀，避免两个租户的同名资源互相覆盖。
 * <p>
 * 这里是唯一的拼接入口，其他服务不要自己拼 {@code t + tenant + "_" + name}，否则后续改规则会漏改。
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
public class PhysicalNameResolver {

    /**
     * 默认租户，保留历史资源名，兼容已有端点和队列。
     */
    public static final String DEFAULT_TENANT = "000000";

    /**
     * 租户编码与数据库 {@code varchar(6)} 对齐，只允许 6 位数字。
     */
    private static final Pattern TENANT_CODE_PATTERN = Pattern.compile("^[0-9]{6}$");

    /**
     * Asterisk realtime 的端点/队列字段长度上限，留出前缀空间。
     */
    private static final int MAX_PHYSICAL_NAME_LENGTH = 80;

    /**
     * 解析分机的 Asterisk 物理端点 ID。
     * <p>
     * 默认租户：{@code 1001 -> 1001}，兼容现有数据库和话机配置。
     * 其他租户：{@code 1001 -> t000001_1001}。
     *
     * @param extension  租户内逻辑分机号，2-16 位数字
     * @param tenantCode 租户编码，空值按默认租户处理
     * @return 全局唯一的 Asterisk 端点 ID
     */
    public String endpointId(String extension, String tenantCode) {
        String ext = requireName(extension, "分机号");
        String tenant = normalizeTenant(tenantCode);
        if (DEFAULT_TENANT.equals(tenant)) {
            return ext;
        }
        return withTenantPrefix(tenant, ext, "分机端点");
    }

    /**
     * 解析队列的 Asterisk 物理队列名。当前批次先固化规则，队列改造直接复用。
     *
     * @param queueCode  租户内逻辑队列名
     * @param tenantCode 租户编码
     * @return 全局唯一的 Asterisk 队列名
     */
    public String queueName(String queueCode, String tenantCode) {
        String code = requireName(queueCode, "队列名");
        String tenant = normalizeTenant(tenantCode);
        if (DEFAULT_TENANT.equals(tenant)) {
            return code;
        }
        return withTenantPrefix(tenant, code, "队列");
    }

    /**
     * 规范化租户编码。空值按默认租户处理，非 6 位数字直接拒绝，避免生成不可回查的物理名。
     */
    public String normalizeTenant(String tenantCode) {
        if (Fc.isBlank(tenantCode)) {
            return DEFAULT_TENANT;
        }
        String tenant = tenantCode.trim();
        CallcenterAssert.isTrue(TENANT_CODE_PATTERN.matcher(tenant).matches(), CallcenterError.Business,
                "租户编码必须是 6 位数字：" + tenantCode);
        return tenant;
    }

    private String withTenantPrefix(String tenant, String name, String label) {
        String physical = "t" + tenant + "_" + name;
        CallcenterAssert.isTrue(physical.length() <= MAX_PHYSICAL_NAME_LENGTH, CallcenterError.Business,
                label + "超过 Asterisk 字段长度上限：" + physical);
        return physical;
    }

    private String requireName(String name, String label) {
        CallcenterAssert.notEmpty(name, CallcenterError.Business, label + "不能为空");
        String value = name.trim();
        CallcenterAssert.isTrue(value.length() <= MAX_PHYSICAL_NAME_LENGTH, CallcenterError.Business,
                label + "过长：" + value);
        return value;
    }
}
