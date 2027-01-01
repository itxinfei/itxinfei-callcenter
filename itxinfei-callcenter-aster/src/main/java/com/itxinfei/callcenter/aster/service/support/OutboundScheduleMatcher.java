package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.aster.constants.TaskStartWayEnum;
import com.itxinfei.callcenter.aster.constants.TaskStatusEnum;
import com.itxinfei.callcenter.aster.dbs.entity.ivr.OutTaskDO;
import com.itxinfei.callcenter.platform.util.Fc;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 外呼任务时间窗判断。
 * <p>
 * 与任务保存时的校验保持一致：时间段格式为 {@code HH:mm-HH:mm} 或 {@code HH:mm~HH:mm}，
 * 结束时间晚于开始时间、不支持跨天；周末可单独配置时间窗。
 *
 * @author itxinfei（心飞为你飞）
 */
public final class OutboundScheduleMatcher {

    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    private OutboundScheduleMatcher() {
    }

    /**
     * 任务在当前时间是否允许拨打。
     * <p>只判断状态、星期和时间窗；定时任务的开始日期只在「自动拉起」时生效，
     * 用户手动点启动视为明确要求提前执行，不再被开始日期挡住。
     */
    public static boolean isDispatchable(OutTaskDO task, LocalDateTime now) {
        if (task == null || task.getStatus() != TaskStatusEnum.ENABLE) {
            return false;
        }
        return isDayAllowed(task, now.toLocalDate())
                && isTimeAllowed(task, now.toLocalDate(), now.toLocalTime());
    }

    /**
     * 定时任务是否到了可以自动置为「进行中」的时机。
     * <p>只对未启动过、开始日期已到、当前落在允许的时间窗内的任务返回 true。
     * 暂停过的任务已经被标记为启动过，不会被定时器重新拉起来。
     */
    public static boolean canActivate(OutTaskDO task, LocalDateTime now) {
        if (task == null || task.getStatus() != TaskStatusEnum.DISABLE) {
            return false;
        }
        if (task.getStartWay() != TaskStartWayEnum.TIMING || task.getStartDate() == null) {
            return false;
        }
        if (Boolean.TRUE.equals(task.getAutoStarted())) {
            return false;
        }
        if (now.toLocalDate().isBefore(task.getStartDate())) {
            return false;
        }
        return isDayAllowed(task, now.toLocalDate())
                && isTimeAllowed(task, now.toLocalDate(), now.toLocalTime());
    }

    /**
     * 星期是否允许拨打；未配置星期时按每天允许处理。
     */
    public static boolean isDayAllowed(OutTaskDO task, LocalDate date) {
        List<Integer> weeks = task.getWeeks();
        if (weeks == null || weeks.isEmpty()) {
            return true;
        }
        return weeks.contains(date.getDayOfWeek().getValue());
    }

    /**
     * 当前时刻是否落在任务的时间段内。
     * <p>时间段为空时按全天允许处理；周六日开启单独时段且配置了周末时段时，优先使用周末时段。
     */
    public static boolean isTimeAllowed(OutTaskDO task, LocalDate date, LocalTime time) {
        List<String> ranges = activeRanges(task, date);
        if (ranges == null || ranges.isEmpty()) {
            return true;
        }
        for (String range : ranges) {
            if (range == null || Fc.isBlank(range)) {
                continue;
            }
            String[] parts = range.trim().split("[~-]", -1);
            if (parts.length != 2) {
                continue;
            }
            LocalTime start = parse(parts[0]);
            LocalTime end = parse(parts[1]);
            if (start == null || end == null || !start.isBefore(end)) {
                continue;
            }
            if (!time.isBefore(start) && time.isBefore(end)) {
                return true;
            }
        }
        return false;
    }

    private static List<String> activeRanges(OutTaskDO task, LocalDate date) {
        boolean weekend = date.getDayOfWeek() == DayOfWeek.SATURDAY || date.getDayOfWeek() == DayOfWeek.SUNDAY;
        if (weekend && Boolean.TRUE.equals(task.getIsWeekend())
                && task.getWeekendTimes() != null && !task.getWeekendTimes().isEmpty()) {
            return task.getWeekendTimes();
        }
        return task.getTimes();
    }

    private static LocalTime parse(String text) {
        if (text == null) {
            return null;
        }
        String value = text.trim();
        if (value.isEmpty()) {
            return null;
        }
        // 兼容 9:00 这类没有前导 0 的写法，保存接口最终也会归一化成 09:00
        if (value.length() == 4 && value.charAt(1) == ':') {
            value = "0" + value;
        }
        try {
            return LocalTime.parse(value, HH_MM);
        } catch (RuntimeException exception) {
            return null;
        }
    }
}
