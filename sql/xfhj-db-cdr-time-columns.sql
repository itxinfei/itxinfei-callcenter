-- 补齐 Asterisk CDR 的 start/answer/end 时间列。
-- cdr_odbc 只写 calldate/duration/billsec，不写这三列；在库侧用触发器按同一口径回填：
--   start  = calldate
--   end    = calldate + duration
--   answer = calldate + (duration - billsec)，仅应答记录
-- 兼容历史数值 disposition（8）和当前字符串 disposition（ANSWERED）。

USE smartaster_asterisk;

DELIMITER $$

DROP TRIGGER IF EXISTS trg_cdr_fill_times$$

CREATE TRIGGER trg_cdr_fill_times
BEFORE INSERT ON smartaster_asterisk.cdr
FOR EACH ROW
BEGIN
    IF NEW.calldate IS NOT NULL THEN
        IF NEW.start IS NULL THEN
            SET NEW.start = NEW.calldate;
        END IF;
        IF NEW.end IS NULL AND NEW.duration IS NOT NULL THEN
            SET NEW.end = DATE_ADD(NEW.calldate, INTERVAL NEW.duration SECOND);
        END IF;
        IF NEW.answer IS NULL
           AND NEW.duration IS NOT NULL
           AND NEW.billsec IS NOT NULL
           AND NEW.duration >= NEW.billsec
           AND NEW.disposition IN ('8', 'ANSWERED') THEN
            SET NEW.answer = DATE_ADD(NEW.calldate, INTERVAL (NEW.duration - NEW.billsec) SECOND);
        END IF;
    END IF;
END$$

DELIMITER ;

-- 回填已有记录；只补空列，不覆盖任何已写入的时间。
UPDATE smartaster_asterisk.cdr
SET start = calldate
WHERE start IS NULL AND calldate IS NOT NULL;

UPDATE smartaster_asterisk.cdr
SET end = DATE_ADD(calldate, INTERVAL duration SECOND)
WHERE end IS NULL AND calldate IS NOT NULL AND duration IS NOT NULL;

UPDATE smartaster_asterisk.cdr
SET answer = DATE_ADD(calldate, INTERVAL (duration - billsec) SECOND)
WHERE answer IS NULL
  AND calldate IS NOT NULL
  AND duration IS NOT NULL
  AND billsec IS NOT NULL
  AND duration >= billsec
  AND disposition IN ('8', 'ANSWERED');

SELECT COUNT(*) AS total,
       SUM(start IS NULL) AS start_null,
       SUM(answer IS NULL) AS answer_null,
       SUM(end IS NULL) AS end_null
FROM smartaster_asterisk.cdr;
