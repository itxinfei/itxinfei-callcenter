-- 租户管理员 RBAC 兜底：授予租户内全量接口权限
-- 背景：租户初始化只建了“租户管理员”角色，未写入功能权限，开启鉴权后该角色所有业务接口 401
-- 平台专属接口仍由 Controller 的 @PlatformOnly 校验拦截，数据范围仍由多租户过滤器隔离
-- 可重复执行；业务库 smartaster

SET @tenant_role_id := (
  SELECT id FROM tb_core_role
  WHERE tenant_code = '000001' AND name = '租户管理员' AND delete_time = 0
  LIMIT 1
);

SET @all_api_function_id := 202611250000000001;

INSERT INTO tb_core_function
  (id, client_id, function_name, code, parent_id, url, function_type, is_hide, sort, create_user, create_org)
SELECT
  @all_api_function_id, 1728752347702018048, '租户管理员全量接口', 'TENANT_ALL_API', -1, '/**', 3, 1, 0, 1, NULL
WHERE @tenant_role_id IS NOT NULL
  AND NOT EXISTS (
    SELECT 1 FROM tb_core_function WHERE code = 'TENANT_ALL_API' AND delete_time = 0
  );

INSERT INTO tb_core_role_function
  (id, role_id, function_id, create_user, create_org)
SELECT 202611250000000002, @tenant_role_id, f.id, 1, NULL
FROM tb_core_function f
WHERE f.code = 'TENANT_ALL_API' AND f.delete_time = 0
  AND @tenant_role_id IS NOT NULL
  AND NOT EXISTS (
    SELECT 1 FROM tb_core_role_function rf
    WHERE rf.role_id = @tenant_role_id AND rf.function_id = f.id AND rf.delete_time = 0
  );
