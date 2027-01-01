package com.itxinfei.callcenter.aster.service.impl;

import com.itxinfei.callcenter.aster.constants.ScheduleTypeEnum;
import com.itxinfei.callcenter.aster.dbs.dao.route.CallRouteDao;
import com.itxinfei.callcenter.aster.dbs.dao.schedule.CallScheduleDao;
import com.itxinfei.callcenter.aster.dbs.dao.schedule.mapper.CallScheduleMapper;
import com.itxinfei.callcenter.aster.dbs.entity.schedule.CallScheduleDO;
import com.itxinfei.callcenter.aster.pojo.vo.schedule.ScheduleQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.schedule.ScheduleVO;
import com.itxinfei.callcenter.aster.service.ICallScheduleService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * 日程服务实现
 *
 * @author itxinfei（心飞为你飞）
 */
@Service
@RequiredArgsConstructor
public class CallScheduleServiceImpl extends BaseServiceImpl<CallScheduleMapper, CallScheduleDO>
        implements ICallScheduleService {

    /**
     * 时分与时分秒都接受，排班表里两种写法都常见
     */
    private static final Pattern TIME_PATTERN = Pattern.compile("^([01]\\d|2[0-3]):[0-5]\\d(:[0-5]\\d)?$");

    private static final String DEFAULT_WORK_CYCLE = "1,2,3,4,5";

    private final CallScheduleDao callScheduleDao;
    private final CallRouteDao callRouteDao;

    @Override
    public Pg<ScheduleVO> page(ScheduleQueryVO query) {
        Pg<CallScheduleDO> source = callScheduleDao.page(query);
        return Pg.of(source.getTotal(), source.getList().stream().map(this::toVO).toList());
    }

    @Override
    public List<ScheduleVO> listEnabled() {
        return callScheduleDao.listEnabled().stream().map(this::toVO).toList();
    }

    @Override
    public ScheduleVO detail(Long id) {
        return toVO(loadById(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean create(CallScheduleDO schedule) {
        normalize(schedule);
        CallcenterAssert.notTrue(callScheduleDao.existsName(schedule.getName(), null), CallcenterError.Business,
                "日程名称已存在");
        if (Fc.isNull(schedule.getLevel())) {
            schedule.setLevel(0);
        }
        if (Fc.isNull(schedule.getType())) {
            schedule.setType(ScheduleTypeEnum.RELATIVE);
        }
        if (Fc.isNull(schedule.getEnabled())) {
            schedule.setEnabled(Boolean.TRUE);
        }
        return save(schedule);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateSchedule(CallScheduleDO schedule) {
        CallcenterAssert.notNull(schedule.getId(), CallcenterError.Business, "日程ID不能为空");
        CallcenterAssert.notNull(getById(schedule.getId()), CallcenterError.Business, "日程不存在");
        normalize(schedule);
        CallcenterAssert.notTrue(callScheduleDao.existsName(schedule.getName(), schedule.getId()), CallcenterError.Business,
                "日程名称已存在");
        return updateById(schedule);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        CallcenterAssert.notNull(getById(id), CallcenterError.Business, "日程不存在");
        CallcenterAssert.notTrue(callRouteDao.existsSchedule(id), CallcenterError.Business,
                "日程仍被路由引用，请先解除路由上的日程或删除该路由");
        return removeById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean changeEnabled(Long id, Boolean enabled) {
        CallcenterAssert.notNull(enabled, CallcenterError.Business, "启用状态不能为空");
        CallScheduleDO schedule = getById(id);
        CallcenterAssert.notNull(schedule, CallcenterError.Business, "日程不存在");
        schedule.setEnabled(enabled);
        return updateById(schedule);
    }

    private CallScheduleDO loadById(Long id) {
        CallScheduleDO schedule = getById(id);
        CallcenterAssert.notNull(schedule, CallcenterError.Business, "日程不存在");
        return schedule;
    }

    private ScheduleVO toVO(CallScheduleDO schedule) {
        ScheduleVO vo = new ScheduleVO();
        BeanUtils.copyProperties(schedule, vo);
        return vo;
    }

    /**
     * 名称去空格、优先级定界、周期去重排序、日期与时间格式校验。
     * 指定时间类型必须给出完整的起止日期；相对时间类型不要求日期。
     */
    private void normalize(CallScheduleDO schedule) {
        schedule.setName(Fc.isBlank(schedule.getName()) ? null : schedule.getName().trim());
        CallcenterAssert.notNull(schedule.getName(), CallcenterError.Business, "日程名称不能为空");

        if (!Fc.isNull(schedule.getLevel())) {
            CallcenterAssert.isTrue(schedule.getLevel() >= 0 && schedule.getLevel() <= 10, CallcenterError.Business,
                    "优先级需在 0-10 之间");
        }

        schedule.setWorkCycle(normalizeWorkCycle(schedule.getWorkCycle()));

        ScheduleTypeEnum type = Fc.isNull(schedule.getType()) ? ScheduleTypeEnum.RELATIVE : schedule.getType();
        if (ScheduleTypeEnum.FIXED.equals(type)) {
            LocalDate startDay = parseDate(schedule.getStartDay(), "开始日期");
            LocalDate endDay = parseDate(schedule.getEndDay(), "结束日期");
            CallcenterAssert.notNull(startDay, CallcenterError.Business, "开始日期不能为空");
            CallcenterAssert.notNull(endDay, CallcenterError.Business, "结束日期不能为空");
            CallcenterAssert.notTrue(endDay.isBefore(startDay), CallcenterError.Business, "结束日期不能早于开始日期");
        } else {
            // 相对时间也允许限定日期，但一旦同时给出起止日期，顺序必须合法
            LocalDate startDay = null;
            LocalDate endDay = null;
            if (Fc.isNotBlank(schedule.getStartDay())) {
                startDay = parseDate(schedule.getStartDay(), "开始日期");
            }
            if (Fc.isNotBlank(schedule.getEndDay())) {
                endDay = parseDate(schedule.getEndDay(), "结束日期");
            }
            if (startDay != null && endDay != null) {
                CallcenterAssert.notTrue(endDay.isBefore(startDay), CallcenterError.Business, "结束日期不能早于开始日期");
            }
        }

        LocalTime start = parseTime(schedule.getStartTime(), "开始时间");
        LocalTime end = parseTime(schedule.getEndTime(), "结束时间");
        CallcenterAssert.notNull(start, CallcenterError.Business, "开始时间不能为空");
        CallcenterAssert.notNull(end, CallcenterError.Business, "结束时间不能为空");
        CallcenterAssert.isTrue(end.isAfter(start), CallcenterError.Business, "结束时间必须晚于开始时间（不支持跨天，跨天请拆成两段）");

        schedule.setStartTime(normalizeTimeText(start));
        schedule.setEndTime(normalizeTimeText(end));
    }

    private String normalizeWorkCycle(String workCycle) {
        if (Fc.isBlank(workCycle)) {
            return DEFAULT_WORK_CYCLE;
        }
        TreeSet<Integer> days = new TreeSet<>();
        List<Integer> parsed = new ArrayList<>();
        for (String item : workCycle.split(",")) {
            String token = item.trim();
            if (token.isEmpty()) {
                continue;
            }
            CallcenterAssert.isTrue(token.matches("^[1-7]$"), CallcenterError.Business,
                    "生效周期只能是 1-7（周一至周日）：" + token);
            int day = Integer.parseInt(token);
            CallcenterAssert.isTrue(days.add(day), CallcenterError.Business, "生效周期存在重复日期：" + day);
            parsed.add(day);
        }
        CallcenterAssert.notTrue(parsed.isEmpty(), CallcenterError.Business, "生效周期不能为空");
        return String.join(",", days.stream().map(String::valueOf).toList());
    }

    private LocalDate parseDate(String value, String label) {
        if (Fc.isBlank(value)) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (Exception exception) {
            CallcenterAssert.isTrue(Boolean.FALSE, CallcenterError.Business, label + "格式应为 yyyy-MM-dd：" + value);
            return null;
        }
    }

    private LocalTime parseTime(String value, String label) {
        if (Fc.isBlank(value)) {
            return null;
        }
        String text = value.trim();
        CallcenterAssert.isTrue(TIME_PATTERN.matcher(text).matches(), CallcenterError.Business,
                label + "格式应为 HH:mm 或 HH:mm:ss：" + value);
        return LocalTime.parse(text.length() == 5 ? text + ":00" : text);
    }

    /**
     * 统一落库成 HH:mm:ss，前端展示与 Asterisk 时间比较逻辑各用同一口径
     */
    private String normalizeTimeText(LocalTime time) {
        return String.format("%02d:%02d:%02d", time.getHour(), time.getMinute(), time.getSecond());
    }
}
