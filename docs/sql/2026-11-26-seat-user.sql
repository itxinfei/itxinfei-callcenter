-- 2026-11-26 坐席绑定系统用户（工单派给组后的认领校验依赖这层关系）
-- 已执行于 192.168.20.88 / smartaster

ALTER TABLE call_seat
    ADD COLUMN user_id bigint NULL COMMENT '绑定的系统用户ID（用于工单处理组归属校验）' AFTER org_id,
    ADD KEY idx_seat_user (user_id);
