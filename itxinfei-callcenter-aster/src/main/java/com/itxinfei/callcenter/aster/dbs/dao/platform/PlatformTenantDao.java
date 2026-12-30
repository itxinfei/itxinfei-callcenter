package com.itxinfei.callcenter.aster.dbs.dao.platform;

import com.itxinfei.callcenter.aster.pojo.vo.platform.PlatformAuditQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.platform.PlatformAuditVO;
import com.itxinfei.callcenter.aster.pojo.vo.platform.PlatformTenantQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.platform.PlatformTenantVO;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import javax.sql.DataSource;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * 平台租户查询与审计写入。
 *
 * <p>平台接口必须跨租户读取，这里直接走 JdbcTemplate 显式 SQL，不依赖当前租户上下文；
 * 业务接口仍然由 MyBatis 租户插件隔离。</p>
 *
 * <p><b>写路径说明（O-T55-03b，2026-12-31 拍板确认）</b>：{@code updateStatus} /
 * {@code updateQuota} 同样直写 {@code tb_core_tenant}，是有意设计而非越界——平台代维要跨租户
 * 定位目标并做字段级控制，若绕回 upms {@code TenantService} 反而拉长链路且拿不到同等控制力。
 * 每次写操作由 {@code PlatformTenantServiceImpl} 落 {@code call_platform_audit} 审计，
 * 租户缓存失效链路已闭合；「禁止跨模块写业务」红线对本类按已确认口径豁免，见 docs/64 §九十一。</p>
 */
@Component
public class PlatformTenantDao {

    private final JdbcTemplate jdbc;

    public PlatformTenantDao(DataSource dataSource) {
        this.jdbc = new JdbcTemplate(dataSource);
    }

    public Pg<PlatformTenantVO> page(PlatformTenantQueryVO query) {
        StringBuilder where = new StringBuilder(" WHERE t.delete_time = 0 ");
        List<Object> params = new ArrayList<>();
        if (Fc.isNotBlank(query.getTenantCode())) {
            where.append(" AND t.tenant_code LIKE ? ");
            params.add("%" + query.getTenantCode().trim() + "%");
        }
        if (Fc.isNotBlank(query.getTenantName())) {
            where.append(" AND t.tenant_name LIKE ? ");
            params.add("%" + query.getTenantName().trim() + "%");
        }
        if (query.getEnabled() != null) {
            where.append(" AND t.enabled = ? ");
            params.add(query.getEnabled());
        }

        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM tb_core_tenant t" + where,
                Long.class, params.toArray());
        params.add(query.limit());
        params.add(query.offset());
        List<PlatformTenantVO> list = jdbc.query("""
                SELECT t.id, t.tenant_code, t.tenant_name, t.domain, t.contact_name, t.contact_phone,
                       t.address, t.account_number, t.expire_time, t.enabled, t.create_time,
                       (SELECT COUNT(*) FROM call_seat s WHERE s.tenant_code = t.tenant_code COLLATE utf8mb4_general_ci AND s.delete_time = 0) AS seat_count,
                       (SELECT COUNT(*) FROM call_skill_group g WHERE g.tenant_code = t.tenant_code COLLATE utf8mb4_general_ci AND g.delete_time = 0) AS skill_count,
                       (SELECT COUNT(*) FROM call_did d WHERE d.tenant_code = t.tenant_code COLLATE utf8mb4_general_ci AND d.delete_time = 0) AS did_count,
                       (SELECT COUNT(*) FROM call_trunk k WHERE k.tenant_code = t.tenant_code COLLATE utf8mb4_general_ci AND k.delete_time = 0) AS trunk_count
                FROM tb_core_tenant t
                """ + where + " ORDER BY t.create_time DESC, t.id DESC LIMIT ? OFFSET ?",
                tenantMapper(), params.toArray());
        return Pg.of(total == null ? 0 : total, list);
    }

    public PlatformTenantVO getByCode(String tenantCode) {
        List<PlatformTenantVO> list = jdbc.query("""
                SELECT t.id, t.tenant_code, t.tenant_name, t.domain, t.contact_name, t.contact_phone,
                       t.address, t.account_number, t.expire_time, t.enabled, t.create_time,
                       (SELECT COUNT(*) FROM call_seat s WHERE s.tenant_code = t.tenant_code COLLATE utf8mb4_general_ci AND s.delete_time = 0) AS seat_count,
                       (SELECT COUNT(*) FROM call_skill_group g WHERE g.tenant_code = t.tenant_code COLLATE utf8mb4_general_ci AND g.delete_time = 0) AS skill_count,
                       (SELECT COUNT(*) FROM call_did d WHERE d.tenant_code = t.tenant_code COLLATE utf8mb4_general_ci AND d.delete_time = 0) AS did_count,
                       (SELECT COUNT(*) FROM call_trunk k WHERE k.tenant_code = t.tenant_code COLLATE utf8mb4_general_ci AND k.delete_time = 0) AS trunk_count
                FROM tb_core_tenant t
                WHERE t.tenant_code = ? AND t.delete_time = 0
                LIMIT 1
                """, tenantMapper(), tenantCode);
        return list.isEmpty() ? null : list.get(0);
    }

    public Integer getEnabled(String tenantCode) {
        List<Integer> list = jdbc.query("""
                SELECT enabled FROM tb_core_tenant
                WHERE tenant_code = ? AND delete_time = 0
                LIMIT 1
                """, (rs, rowNum) -> rs.getInt("enabled"), tenantCode);
        return list.isEmpty() ? null : list.get(0);
    }

    public int updateStatus(String tenantCode, boolean enabled, Long operatorId) {
        // 加 enabled <> ?：值未变化时命中 0 行，上层的「状态未变化」断言才真正生效（D-T9-02）
        return jdbc.update("""
                UPDATE tb_core_tenant
                SET enabled = ?, update_user = ?, update_time = NOW()
                WHERE tenant_code = ? AND delete_time = 0 AND enabled <> ?
                """, enabled ? 1 : 0, operatorId, tenantCode, enabled ? 1 : 0);
    }

    public int updateQuota(String tenantCode, Integer accountNumber, Date expireTime, String licenseKey, Long operatorId) {
        StringBuilder sql = new StringBuilder("UPDATE tb_core_tenant SET update_user = ?, update_time = NOW() ");
        List<Object> params = new ArrayList<>();
        params.add(operatorId);
        if (accountNumber != null) {
            sql.append(", account_number = ? ");
            params.add(accountNumber);
        }
        if (expireTime != null) {
            sql.append(", expire_time = ? ");
            params.add(new Timestamp(expireTime.getTime()));
        }
        // license_key 是运行时额度/到期的真源，列与 key 必须同批落库（O-T55-01）
        if (licenseKey != null) {
            sql.append(", license_key = ? ");
            params.add(licenseKey);
        }
        sql.append(" WHERE tenant_code = ? AND delete_time = 0 ");
        params.add(tenantCode);
        return jdbc.update(sql.toString(), params.toArray());
    }

    public void insertAudit(PlatformAuditVO audit) {
        jdbc.update("""
                INSERT INTO call_platform_audit
                (id, operator_id, operator_login, source_tenant, target_tenant, action, reason, detail,
                 token_fingerprint, expire_time, create_time, delete_time)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NOW(), 0)
                """,
                audit.getId(), audit.getOperatorId(), audit.getOperatorLogin(), audit.getSourceTenant(),
                audit.getTargetTenant(), audit.getAction(), audit.getReason(), audit.getDetail(),
                audit.getTokenFingerprint(),
                audit.getExpireTime() == null ? null : new Timestamp(audit.getExpireTime().getTime()));
    }

    public Pg<PlatformAuditVO> pageAudit(PlatformAuditQueryVO query) {
        StringBuilder where = new StringBuilder(" WHERE a.delete_time = 0 ");
        List<Object> params = new ArrayList<>();
        if (Fc.isNotBlank(query.getTargetTenant())) {
            where.append(" AND a.target_tenant = ? ");
            params.add(query.getTargetTenant().trim());
        }
        if (Fc.isNotBlank(query.getAction())) {
            where.append(" AND a.action = ? ");
            params.add(query.getAction().trim());
        }

        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM call_platform_audit a" + where,
                Long.class, params.toArray());
        params.add(query.limit());
        params.add(query.offset());
        List<PlatformAuditVO> list = jdbc.query("""
                SELECT a.id, a.operator_id, a.operator_login, a.source_tenant, a.target_tenant, a.action,
                       a.reason, a.detail, a.token_fingerprint, a.expire_time, a.create_time
                FROM call_platform_audit a
                """ + where + " ORDER BY a.create_time DESC, a.id DESC LIMIT ? OFFSET ?",
                auditMapper(), params.toArray());
        return Pg.of(total == null ? 0 : total, list);
    }

    private RowMapper<PlatformTenantVO> tenantMapper() {
        return (rs, rowNum) -> {
            PlatformTenantVO vo = new PlatformTenantVO();
            vo.setId(rs.getLong("id"));
            vo.setTenantCode(rs.getString("tenant_code"));
            vo.setTenantName(rs.getString("tenant_name"));
            vo.setDomain(rs.getString("domain"));
            vo.setContactName(rs.getString("contact_name"));
            vo.setContactPhone(rs.getString("contact_phone"));
            vo.setAddress(rs.getString("address"));
            Object accountNumber = rs.getObject("account_number");
            vo.setAccountNumber(accountNumber == null ? null : ((Number) accountNumber).intValue());
            vo.setExpireTime(time(rs, "expire_time"));
            vo.setEnabled(rs.getInt("enabled"));
            vo.setCreateTime(time(rs, "create_time"));
            vo.setSeatCount(rs.getLong("seat_count"));
            vo.setSkillCount(rs.getLong("skill_count"));
            vo.setDidCount(rs.getLong("did_count"));
            vo.setTrunkCount(rs.getLong("trunk_count"));
            return vo;
        };
    }

    private RowMapper<PlatformAuditVO> auditMapper() {
        return (rs, rowNum) -> {
            PlatformAuditVO vo = new PlatformAuditVO();
            vo.setId(rs.getLong("id"));
            vo.setOperatorId(rs.getLong("operator_id"));
            vo.setOperatorLogin(rs.getString("operator_login"));
            vo.setSourceTenant(rs.getString("source_tenant"));
            vo.setTargetTenant(rs.getString("target_tenant"));
            vo.setAction(rs.getString("action"));
            vo.setReason(rs.getString("reason"));
            vo.setDetail(rs.getString("detail"));
            vo.setTokenFingerprint(rs.getString("token_fingerprint"));
            vo.setExpireTime(time(rs, "expire_time"));
            vo.setCreateTime(time(rs, "create_time"));
            return vo;
        };
    }

    private static Date time(ResultSet rs, String column) throws SQLException {
        Timestamp timestamp = rs.getTimestamp(column);
        return timestamp == null ? null : new Date(timestamp.getTime());
    }
}
