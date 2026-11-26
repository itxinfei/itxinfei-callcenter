-- ============================================================
-- 多厂商大模型接入改造：模型表增加「接入协议」+ 字典种子
-- 库：smartaster（业务库）
-- 说明：第 1 步仅首次执行（重复执行会报列已存在）；第 2~4 步可重复执行（按主键幂等）
-- ============================================================

-- 1. 模型表增加接入协议列
ALTER TABLE `call_model`
    ADD COLUMN `protocol` VARCHAR(32) NOT NULL DEFAULT 'openai-realtime'
    COMMENT '接入协议：openai-realtime/openai-chat/volc-realtime/iflytek-ws/cascaded'
    AFTER `type`;

-- 2. 字典类型：模型接入协议（对应 DictTypeConstants.MODEL_PROTOCOL）
INSERT INTO `tb_core_dict_type` (`id`, `dict_type_code`, `dict_type_name`, `sort_num`)
VALUES (110717839414000111, 'MODEL_PROTOCOL', '模型接入协议', 1)
ON DUPLICATE KEY UPDATE `dict_type_name` = VALUES(`dict_type_name`);

-- 3. 协议字典项（000000 / 68TYD1 / 7DOUUS 各一份）
INSERT INTO `tb_core_dict` (`id`, `dict_type_code`, `code`, `name`, `sort_num`, `locale`, `tenant_code`) VALUES
(1107182000010010, 'MODEL_PROTOCOL', 'openai-realtime', 'OpenAI Realtime 协议', 10, 'zh-CN', '000000'),
(1107182000010020, 'MODEL_PROTOCOL', 'openai-chat',     'OpenAI Chat 兼容',          20, 'zh-CN', '000000'),
(1107182000010030, 'MODEL_PROTOCOL', 'volc-realtime',   '火山豆包实时语音',                            30, 'zh-CN', '000000'),
(1107182000010040, 'MODEL_PROTOCOL', 'iflytek-ws',      '讯飞星火 WebSocket',                          40, 'zh-CN', '000000'),
(1107182000010050, 'MODEL_PROTOCOL', 'cascaded',        '级联（ASR+LLM+TTS）',                50, 'zh-CN', '000000'),
(1107182000020010, 'MODEL_PROTOCOL', 'openai-realtime', 'OpenAI Realtime 协议', 10, 'zh-CN', '68TYD1'),
(1107182000020020, 'MODEL_PROTOCOL', 'openai-chat',     'OpenAI Chat 兼容',          20, 'zh-CN', '68TYD1'),
(1107182000020030, 'MODEL_PROTOCOL', 'volc-realtime',   '火山豆包实时语音',                            30, 'zh-CN', '68TYD1'),
(1107182000020040, 'MODEL_PROTOCOL', 'iflytek-ws',      '讯飞星火 WebSocket',                          40, 'zh-CN', '68TYD1'),
(1107182000020050, 'MODEL_PROTOCOL', 'cascaded',        '级联（ASR+LLM+TTS）',                50, 'zh-CN', '68TYD1'),
(1107182000030010, 'MODEL_PROTOCOL', 'openai-realtime', 'OpenAI Realtime 协议', 10, 'zh-CN', '7DOUUS'),
(1107182000030020, 'MODEL_PROTOCOL', 'openai-chat',     'OpenAI Chat 兼容',          20, 'zh-CN', '7DOUUS'),
(1107182000030030, 'MODEL_PROTOCOL', 'volc-realtime',   '火山豆包实时语音',                            30, 'zh-CN', '7DOUUS'),
(1107182000030040, 'MODEL_PROTOCOL', 'iflytek-ws',      '讯飞星火 WebSocket',                          40, 'zh-CN', '7DOUUS'),
(1107182000030050, 'MODEL_PROTOCOL', 'cascaded',        '级联（ASR+LLM+TTS）',                50, 'zh-CN', '7DOUUS')
ON DUPLICATE KEY UPDATE `name` = VALUES(`name`), `sort_num` = VALUES(`sort_num`);

-- 4. 厂商字典补齐（原只有 dashscope；后台字典管理页可继续增删）
INSERT INTO `tb_core_dict` (`id`, `dict_type_code`, `code`, `name`, `sort_num`, `locale`, `tenant_code`) VALUES
(1107183000010010, 'MODEL_PROVIDER', 'dashscope',   '阿里云百炼',         1,  'zh-CN', '000000'),
(1107183000010020, 'MODEL_PROVIDER', 'volcengine',  '火山引擎',           2,  'zh-CN', '000000'),
(1107183000010030, 'MODEL_PROVIDER', 'deepseek',    '深度求索 DeepSeek',  3,  'zh-CN', '000000'),
(1107183000010040, 'MODEL_PROVIDER', 'zhipu',       '智谱 GLM',           4,  'zh-CN', '000000'),
(1107183000010050, 'MODEL_PROVIDER', 'moonshot',    '月之暗面 Kimi',      5,  'zh-CN', '000000'),
(1107183000010060, 'MODEL_PROVIDER', 'minimax',     'MiniMax',            6,  'zh-CN', '000000'),
(1107183000010070, 'MODEL_PROVIDER', 'iflytek',     '科大讯飞',           7,  'zh-CN', '000000'),
(1107183000010080, 'MODEL_PROVIDER', 'qianfan',     '百度千帆',           8,  'zh-CN', '000000'),
(1107183000010090, 'MODEL_PROVIDER', 'hunyuan',     '腾讯混元',           9,  'zh-CN', '000000'),
(1107183000010100, 'MODEL_PROVIDER', 'baichuan',    '百川智能',           10, 'zh-CN', '000000'),
(1107183000010110, 'MODEL_PROVIDER', 'stepfun',     '阶跃星辰',           11, 'zh-CN', '000000'),
(1107183000010120, 'MODEL_PROVIDER', 'lingyiwanwu', '零一万物',           12, 'zh-CN', '000000'),
(1107183000010130, 'MODEL_PROVIDER', 'openai',      'OpenAI',             13, 'zh-CN', '000000'),
(1107183000020010, 'MODEL_PROVIDER', 'dashscope',   '阿里云百炼',         1,  'zh-CN', '68TYD1'),
(1107183000020020, 'MODEL_PROVIDER', 'volcengine',  '火山引擎',           2,  'zh-CN', '68TYD1'),
(1107183000020030, 'MODEL_PROVIDER', 'deepseek',    '深度求索 DeepSeek',  3,  'zh-CN', '68TYD1'),
(1107183000020040, 'MODEL_PROVIDER', 'zhipu',       '智谱 GLM',           4,  'zh-CN', '68TYD1'),
(1107183000020050, 'MODEL_PROVIDER', 'moonshot',    '月之暗面 Kimi',      5,  'zh-CN', '68TYD1'),
(1107183000020060, 'MODEL_PROVIDER', 'minimax',     'MiniMax',            6,  'zh-CN', '68TYD1'),
(1107183000020070, 'MODEL_PROVIDER', 'iflytek',     '科大讯飞',           7,  'zh-CN', '68TYD1'),
(1107183000020080, 'MODEL_PROVIDER', 'qianfan',     '百度千帆',           8,  'zh-CN', '68TYD1'),
(1107183000020090, 'MODEL_PROVIDER', 'hunyuan',     '腾讯混元',           9,  'zh-CN', '68TYD1'),
(1107183000020100, 'MODEL_PROVIDER', 'baichuan',    '百川智能',           10, 'zh-CN', '68TYD1'),
(1107183000020110, 'MODEL_PROVIDER', 'stepfun',     '阶跃星辰',           11, 'zh-CN', '68TYD1'),
(1107183000020120, 'MODEL_PROVIDER', 'lingyiwanwu', '零一万物',           12, 'zh-CN', '68TYD1'),
(1107183000020130, 'MODEL_PROVIDER', 'openai',      'OpenAI',             13, 'zh-CN', '68TYD1'),
(1107183000030010, 'MODEL_PROVIDER', 'dashscope',   '阿里云百炼',         1,  'zh-CN', '7DOUUS'),
(1107183000030020, 'MODEL_PROVIDER', 'volcengine',  '火山引擎',           2,  'zh-CN', '7DOUUS'),
(1107183000030030, 'MODEL_PROVIDER', 'deepseek',    '深度求索 DeepSeek',  3,  'zh-CN', '7DOUUS'),
(1107183000030040, 'MODEL_PROVIDER', 'zhipu',       '智谱 GLM',           4,  'zh-CN', '7DOUUS'),
(1107183000030050, 'MODEL_PROVIDER', 'moonshot',    '月之暗面 Kimi',      5,  'zh-CN', '7DOUUS'),
(1107183000030060, 'MODEL_PROVIDER', 'minimax',     'MiniMax',            6,  'zh-CN', '7DOUUS'),
(1107183000030070, 'MODEL_PROVIDER', 'iflytek',     '科大讯飞',           7,  'zh-CN', '7DOUUS'),
(1107183000030080, 'MODEL_PROVIDER', 'qianfan',     '百度千帆',           8,  'zh-CN', '7DOUUS'),
(1107183000030090, 'MODEL_PROVIDER', 'hunyuan',     '腾讯混元',           9,  'zh-CN', '7DOUUS'),
(1107183000030100, 'MODEL_PROVIDER', 'baichuan',    '百川智能',           10, 'zh-CN', '7DOUUS'),
(1107183000030110, 'MODEL_PROVIDER', 'stepfun',     '阶跃星辰',           11, 'zh-CN', '7DOUUS'),
(1107183000030120, 'MODEL_PROVIDER', 'lingyiwanwu', '零一万物',           12, 'zh-CN', '7DOUUS'),
(1107183000030130, 'MODEL_PROVIDER', 'openai',      'OpenAI',             13, 'zh-CN', '7DOUUS')
ON DUPLICATE KEY UPDATE `name` = VALUES(`name`), `sort_num` = VALUES(`sort_num`);

-- 4.1 存量镜像库的 MODEL_PROVIDER 里已有一条老的 dashscope（雪花 id，名字同为「阿里云百炼」），
--     与新插入的这条重复，会让下拉出现两个「阿里云百炼」。停用旧记录，数据保留可回溯：
--     UPDATE tb_core_dict SET is_stop = 1
--      WHERE dict_type_code = 'MODEL_PROVIDER' AND code = 'dashscope'
--        AND id NOT IN (1107183000010010, 1107183000020010, 1107183000030010);
--     全新库没有旧记录，这段不需要执行。
