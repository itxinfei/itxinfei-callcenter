-- B7 多租户数据体检：只读，不修改数据
-- 用法：mysql -uroot -p smartaster < sql/xfhj-tenant-data-audit.sql

SELECT 'tenant_code 缺失' AS check_item, 'call_seat' AS table_name, COUNT(*) AS bad_rows
FROM call_seat WHERE delete_time = 0 AND (tenant_code IS NULL OR tenant_code = '')
UNION ALL SELECT 'tenant_code 缺失', 'call_skill_group', COUNT(*) FROM call_skill_group WHERE delete_time = 0 AND (tenant_code IS NULL OR tenant_code = '')
UNION ALL SELECT 'tenant_code 缺失', 'call_trunk', COUNT(*) FROM call_trunk WHERE delete_time = 0 AND (tenant_code IS NULL OR tenant_code = '')
UNION ALL SELECT 'tenant_code 缺失', 'call_did', COUNT(*) FROM call_did WHERE delete_time = 0 AND (tenant_code IS NULL OR tenant_code = '')
UNION ALL SELECT 'tenant_code 缺失', 'call_route', COUNT(*) FROM call_route WHERE delete_time = 0 AND (tenant_code IS NULL OR tenant_code = '')
UNION ALL SELECT 'tenant_code 缺失', 'call_number', COUNT(*) FROM call_number WHERE delete_time = 0 AND (tenant_code IS NULL OR tenant_code = '')
UNION ALL SELECT 'tenant_code 缺失', 'call_number_pool', COUNT(*) FROM call_number_pool WHERE delete_time = 0 AND (tenant_code IS NULL OR tenant_code = '')
UNION ALL SELECT 'tenant_code 缺失', 'call_schedule', COUNT(*) FROM call_schedule WHERE delete_time = 0 AND (tenant_code IS NULL OR tenant_code = '')
UNION ALL SELECT 'tenant_code 缺失', 'call_voice_file', COUNT(*) FROM call_voice_file WHERE delete_time = 0 AND (tenant_code IS NULL OR tenant_code = '')
UNION ALL SELECT 'tenant_code 缺失', 'ivr_out_task', COUNT(*) FROM ivr_out_task WHERE delete_time = 0 AND (tenant_code IS NULL OR tenant_code = '');

SELECT 'DID 中继租户不一致' AS check_item, COUNT(*) AS bad_rows
FROM call_did d JOIN call_trunk t ON t.id = d.trunk_id
WHERE d.delete_time = 0 AND t.delete_time = 0 AND d.tenant_code COLLATE utf8mb4_general_ci <> t.tenant_code;

SELECT 'DID 路由租户不一致' AS check_item, COUNT(*) AS bad_rows
FROM call_did d JOIN call_route r ON r.id = d.route_id
WHERE d.delete_time = 0 AND r.delete_time = 0 AND d.tenant_code COLLATE utf8mb4_general_ci <> r.tenant_code;

SELECT 'DID 号码与 call_number 重复' AS check_item, COUNT(*) AS bad_rows
FROM call_did d JOIN call_number n ON n.phone = d.phone
WHERE d.delete_time = 0 AND n.delete_time = 0;

SELECT '存量入站号码待迁移' AS check_item, COUNT(*) AS rows_waiting
FROM call_number n
WHERE n.delete_time = 0 AND n.type = 2;

SELECT '停用租户仍有业务数据' AS check_item,
       (SELECT COUNT(*) FROM call_seat s JOIN tb_core_tenant t ON s.tenant_code = t.tenant_code COLLATE utf8mb4_general_ci WHERE s.delete_time = 0 AND t.delete_time = 0 AND t.enabled = 0)
     + (SELECT COUNT(*) FROM call_skill_group g JOIN tb_core_tenant t ON g.tenant_code = t.tenant_code COLLATE utf8mb4_general_ci WHERE g.delete_time = 0 AND t.delete_time = 0 AND t.enabled = 0)
     + (SELECT COUNT(*) FROM call_trunk k JOIN tb_core_tenant t ON k.tenant_code = t.tenant_code COLLATE utf8mb4_general_ci WHERE k.delete_time = 0 AND t.delete_time = 0 AND t.enabled = 0)
     + (SELECT COUNT(*) FROM call_did d JOIN tb_core_tenant t ON d.tenant_code = t.tenant_code COLLATE utf8mb4_general_ci WHERE d.delete_time = 0 AND t.delete_time = 0 AND t.enabled = 0)
       AS bad_rows;
