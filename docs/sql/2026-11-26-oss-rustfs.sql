-- 把对象存储切到 88 上已运行的 RustFS（S3 兼容），默认存储改为 RUSTFS
-- 说明：category 必须填 OssCategoryEnum 的值（aws），code 是 tb_resource_file.storage_type 里落的标识
INSERT INTO tb_resource_oss (id, category, name, code, access_key, secret_key, internal_address, external_address, bucket_name, region, is_system, is_default)
VALUES (115100000000000001, 'aws', 'RustFS 对象存储', 'RUSTFS', 'minioadmin', 'itxinfei123',
        'http://192.168.20.88:9000', 'http://192.168.20.88:9000', 'xfhj', 'us-east-1', 0, 1);

-- 只允许一条默认记录
UPDATE tb_resource_oss SET is_default = 0 WHERE code = 'SERVER';
