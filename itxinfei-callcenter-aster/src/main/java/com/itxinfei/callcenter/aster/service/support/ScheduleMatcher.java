package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.aster.dbs.dao.schedule.CallScheduleDao;
import com.itxinfei.callcenter.aster.dbs.entity.schedule.CallScheduleDO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.platform.util.Fc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 日程命中判断：日期区间 + 周几 + 每日时段。
 * <p>
 * 判定口径与 {@code CallScheduleServiceImpl} 的校验一致：日期/时间都可为空，
 * 为空表示该维度不限制；周几基于 ISO 的 1=周一 … 7=周日。
 *
 * @author itxinfei（心飞为你飞）
 */
@Component
@RequiredArgsConstructor
public class ScheduleMatcher {

    private final CallScheduleDao callScheduleDao;

    /**
     * 日程在当前时刻是否生效；日程不存在或未启用均视为不生效
     */
    public boolean isActive(Long scheduleId, LocalDateTime now) {
        if (Fc.isNull(scheduleId)) {
            return true;
        }
        CallScheduleDO schedule = callScheduleDao.getById(scheduleId);
        if (Fc.isNull(schedule) || Boolean.FALSE.equals(schedule.getEnabled())) {
            return false;
        }
        LocalDateTime time = Fc.isNull(now) ? LocalDateTime.now() : now;
        LocalDate day = time.toLocalDate();

        if (Fc.isNotBlank(schedule.getStartDay()) && day.isBefore(parseDate(schedule.getStartDay()))) {
            return false;
        }
        if (Fc.isNotBlank(schedule.getEndDay()) && day.isAfter(parseDate(schedule.getEndDay()))) {
            return false;
        }
        if (!matchWorkCycle(schedule.getWorkCycle(), day)) {
            return false;
        }
        return matchTime(schedule.getStartTime(), schedule.getEndTime(), time.toLocalTime());
    }

    private boolean matchWorkCycle(String workCycle, LocalDate day) {
        if (Fc.isBlank(workCycle)) {
            return true;
        }
        String current = String.valueOf(day.getDayOfWeek().getValue());
        for (String item : workCycle.split(",")) {
            if (current.equals(item.trim())) {
                return true;
            }
        }
        return false;
    }

    private boolean matchTime(String startText, String endText, LocalTime now) {
        if (Fc.isBlank(startText) && Fc.isBlank(endText)) {
            return true;
        }
        LocalTime start = Fc.isBlank(startText) ? LocalTime.MIN : parseTime(startText);
        LocalTime end;
        if (Fc.isBlank(endText)
                || "24:00".equals(endText.trim())
                || "24:00:00".equals(endText.trim())) {
            // 24:00 不是合法 LocalTime，按当天结束处理
            end = LocalTime.MAX;
        } else {
            end = parseTime(endText);
        }
        return !now.isBefore(start) && !now.isAfter(end);
    }

    private LocalDate parseDate(String text) {
        return LocalDate.parse(text.trim());
    }

    private LocalTime parseTime(String text) {
        String value = text.trim();
        return LocalTime.parse(value.length() == 5 ? value + ":00" : value);
    }
}
