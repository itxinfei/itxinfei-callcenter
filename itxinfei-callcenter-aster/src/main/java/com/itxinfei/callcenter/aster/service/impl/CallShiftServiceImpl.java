package com.itxinfei.callcenter.aster.service.impl;

import com.itxinfei.callcenter.aster.dbs.dao.seat.CallSeatScheduleDao;
import com.itxinfei.callcenter.aster.dbs.dao.seat.CallShiftDao;
import com.itxinfei.callcenter.aster.dbs.dao.seat.mapper.CallShiftMapper;
import com.itxinfei.callcenter.aster.dbs.entity.seat.CallShiftDO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.ShiftQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.ShiftVO;
import com.itxinfei.callcenter.aster.service.ICallShiftService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.time.LocalTime;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 坐席班次服务实现。
 *
 * @author itxinfei（心飞为你飞）
 */
@Service
@RequiredArgsConstructor
public class CallShiftServiceImpl extends BaseServiceImpl<CallShiftMapper, CallShiftDO>
        implements ICallShiftService {

    /**
     * 时分与时分秒都接受，与日程（call_schedule）保持同一口径。
     */
    private static final Pattern TIME_PATTERN = Pattern.compile("^([01]\\d|2[0-3]):[0-5]\\d(:[0-5]\\d)?$");

    private final CallShiftDao callShiftDao;
    private final CallSeatScheduleDao callSeatScheduleDao;

    @Override
    public Pg<ShiftVO> page(ShiftQueryVO query) {
        Pg<CallShiftDO> source = callShiftDao.page(query);
        return Pg.of(source.getTotal(), source.getList().stream().map(this::toVO).toList());
    }

    @Override
    public List<ShiftVO> listEnabled() {
        return callShiftDao.listEnabled().stream().map(this::toVO).toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean create(CallShiftDO shift) {
        normalize(shift);
        CallcenterAssert.notTrue(callShiftDao.existsName(shift.getName(), null), CallcenterError.Business, "班次名称已存在");
        if (Fc.isNull(shift.getEnabled())) {
            shift.setEnabled(Boolean.TRUE);
        }
        return save(shift);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateShift(CallShiftDO shift) {
        CallcenterAssert.notNull(shift.getId(), CallcenterError.Business, "班次ID不能为空");
        CallcenterAssert.notNull(getById(shift.getId()), CallcenterError.Business, "班次不存在");
        normalize(shift);
        CallcenterAssert.notTrue(callShiftDao.existsName(shift.getName(), shift.getId()), CallcenterError.Business,
                "班次名称已存在");
        return updateById(shift);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        CallcenterAssert.notNull(getById(id), CallcenterError.Business, "班次不存在");
        CallcenterAssert.notTrue(callSeatScheduleDao.countByShift(id) > 0, CallcenterError.Business,
                "班次仍被排班引用，请先调整相关排班");
        return removeById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean changeEnabled(Long id, Boolean enabled) {
        CallcenterAssert.notNull(enabled, CallcenterError.Business, "启用状态不能为空");
        CallShiftDO shift = getById(id);
        CallcenterAssert.notNull(shift, CallcenterError.Business, "班次不存在");
        shift.setEnabled(enabled);
        return updateById(shift);
    }

    private ShiftVO toVO(CallShiftDO shift) {
        ShiftVO vo = new ShiftVO();
        BeanUtils.copyProperties(shift, vo);
        return vo;
    }

    /**
     * 名称去空格、时间格式校验并统一落库成 HH:mm:ss。
     * <p>允许结束时间小于开始时间（跨天到次日结束），本批不做跨天归属计算，只按原样存储展示。</p>
     */
    private void normalize(CallShiftDO shift) {
        shift.setName(Fc.isBlank(shift.getName()) ? null : shift.getName().trim());
        CallcenterAssert.notNull(shift.getName(), CallcenterError.Business, "班次名称不能为空");
        shift.setStartTime(normalizeTime(shift.getStartTime(), "开始时间"));
        shift.setEndTime(normalizeTime(shift.getEndTime(), "结束时间"));
        CallcenterAssert.notTrue(shift.getStartTime().equals(shift.getEndTime()), CallcenterError.Business,
                "开始时间与结束时间不能相同");
    }

    private String normalizeTime(String value, String label) {
        if (Fc.isBlank(value)) {
            CallcenterAssert.isTrue(Boolean.FALSE, CallcenterError.Business, label + "不能为空");
        }
        String text = value.trim();
        CallcenterAssert.isTrue(TIME_PATTERN.matcher(text).matches(), CallcenterError.Business,
                label + "格式应为 HH:mm 或 HH:mm:ss：" + value);
        LocalTime time = LocalTime.parse(text.length() == 5 ? text + ":00" : text);
        return String.format("%02d:%02d:%02d", time.getHour(), time.getMinute(), time.getSecond());
    }
}
