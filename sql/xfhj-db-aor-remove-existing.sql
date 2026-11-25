-- 存量坐席 AOR 修正：坐席固定单联系人，换 IP/端口重注册时允许新 Contact 顶掉旧 Contact
-- 只处理 attend 端点，不动 line/trunk；新开坐席由 ExtensionProvisioner 写入 remove_existing=yes
UPDATE smartaster_asterisk.ps_aors a
JOIN smartaster_asterisk.ps_endpoints e ON e.aors = a.id
SET a.remove_existing = 'yes'
WHERE e.business_type = 'attend'
  AND (a.remove_existing IS NULL OR a.remove_existing <> 'yes');

SELECT a.id, e.id AS endpoint_id, a.remove_existing
FROM smartaster_asterisk.ps_aors a
JOIN smartaster_asterisk.ps_endpoints e ON e.aors = a.id
WHERE e.business_type = 'attend'
ORDER BY e.id;
