-- 质检评分规则搬后台：五维名称/含义/满分 + 优秀线/合格线都存 JSON，改规则不动代码
-- 库：smartaster，MySQL 8.4；重复执行 ADD COLUMN 会报 Duplicate column，可忽略。

ALTER TABLE `call_quality_setting`
    ADD COLUMN `rules` text NULL COMMENT '评分规则 JSON：dimensions(五维 key/name/hint/max) + excellent + pass' AFTER `prompt`;

-- 存量行没有规则时后端按内置默认值跑，不回写；在后台「质检设置 → 评分规则」保存一次即落库。
-- 示例（也是内置默认值）：
-- {"dimensions":[
--   {"key":"service","name":"服务态度","hint":"语气礼貌、耐心、不敷衍","max":20},
--   {"key":"business","name":"业务准确","hint":"答案正确、流程完整、无错漏","max":20},
--   {"key":"standard","name":"沟通规范","hint":"开场收尾语规范、无禁语","max":20},
--   {"key":"emotion","name":"情绪控制","hint":"不急不躁、能化解冲突","max":20},
--   {"key":"record","name":"信息记录","hint":"关键信息完整、可追溯","max":20}],
--  "excellent":90,"pass":70}
