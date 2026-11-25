-- 坐席分机切到内部互拨上下文：from-internal 只在本租户命名空间内找目标。
-- TENANT_ID 通过 PJSIP endpoint 的 set_var 注入：默认租户 000000，其他租户 6 位编码。
-- 只处理已有 context 的 attend 端点；纯手机坐席（context 为 NULL）不动。
UPDATE smartaster_asterisk.ps_endpoints
SET context = 'from-internal'
WHERE business_type = 'attend'
  AND context = 'outbound-dialer';

UPDATE smartaster_asterisk.ps_endpoints
SET set_var = 'TENANT_ID=000000'
WHERE business_type = 'attend'
  AND context IS NOT NULL
  AND id NOT REGEXP '^t[0-9]{6}_'
  AND (set_var IS NULL OR set_var = '' OR set_var LIKE 'TENANT_ID=%');

UPDATE smartaster_asterisk.ps_endpoints
SET set_var = CONCAT('TENANT_ID=', SUBSTRING(id, 2, 6))
WHERE business_type = 'attend'
  AND context IS NOT NULL
  AND id REGEXP '^t[0-9]{6}_'
  AND (set_var IS NULL OR set_var = '' OR set_var LIKE 'TENANT_ID=%');

SELECT id, business_type, context, callerid, tenantid, set_var
FROM smartaster_asterisk.ps_endpoints
WHERE business_type = 'attend'
ORDER BY id;
