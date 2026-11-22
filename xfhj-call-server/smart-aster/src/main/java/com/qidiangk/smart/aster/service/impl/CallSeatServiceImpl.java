package com.qidiangk.smart.aster.service.impl;

import com.qidiangk.smart.aster.constants.SeatStatusEnum;
import com.qidiangk.smart.aster.dbs.dao.seat.CallSeatDao;
import com.qidiangk.smart.aster.dbs.dao.seat.mapper.CallSeatMapper;
import com.qidiangk.smart.aster.dbs.entity.seat.CallSeatDO;
import com.qidiangk.smart.aster.pojo.vo.seat.SeatQueryVO;
import com.qidiangk.smart.aster.service.ICallSeatService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import top.jpower.core.dbs.service.impl.BaseServiceImpl;
import top.jpower.core.dbs.support.Wrappers;
import top.jpower.core.exception.enums.JpowerError;
import top.jpower.core.exception.throwable.JpowerAssert;
import top.jpower.core.util.rsp.Pg;
import top.jpower.core.util.utils.Fc;

/**
 * 人工坐席服务实现
 *
 * @author 心飞
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CallSeatServiceImpl extends BaseServiceImpl<CallSeatMapper, CallSeatDO> implements ICallSeatService {

    /**
     * 最大并发：1 个坐席同一时刻能接的电话数。上限与前端输入框保持一致，防止脏数据
     */
    private static final int DEFAULT_MAX_CONCURRENT = 1;
    private static final int MIN_MAX_CONCURRENT = 1;
    private static final int MAX_MAX_CONCURRENT = 10;

    private final CallSeatDao callSeatDao;

    @Override
    public Pg<CallSeatDO> page(SeatQueryVO query) {
        return callSeatDao.page(query);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean create(CallSeatDO seat) {
        JpowerAssert.notTrue(callSeatDao.existsSeatNo(seat.getSeatNo(), null), JpowerError.Business, "工号已存在");
        normalizeAndCheck(seat, null, true);
        if (Fc.isNull(seat.getStatus())) {
            seat.setStatus(SeatStatusEnum.OFFLINE);
        }
        if (Fc.isNull(seat.getEnabled())) {
            seat.setEnabled(Boolean.TRUE);
        }
        return save(seat);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateSeat(CallSeatDO seat) {
        JpowerAssert.notNull(seat.getId(), JpowerError.Business, "坐席ID不能为空");
        JpowerAssert.notNull(getById(seat.getId()), JpowerError.Business, "坐席不存在");
        JpowerAssert.notTrue(callSeatDao.existsSeatNo(seat.getSeatNo(), seat.getId()), JpowerError.Business, "工号已存在");
        normalizeAndCheck(seat, seat.getId(), false);
        return updateById(seat);
    }

    /**
     * 统一处理分机号与并发上限：分机去空格并校验唯一，并发数必须落在 1-10。
     * <p>
     * 编辑时空白分机视为「不修改」而不是「解绑」：updateById 会忽略 null 字段，
     * 想真正解绑需要单独的接口，当前版本不做静默解绑，避免误清已有分机。
     */
    private void normalizeAndCheck(CallSeatDO seat, Long excludeId, boolean create) {
        if (Fc.isNotBlank(seat.getExtension())) {
            String extension = seat.getExtension().trim();
            JpowerAssert.notTrue(callSeatDao.existsExtension(extension, excludeId), JpowerError.Business,
                    "分机号已被其他坐席占用：" + extension);
            seat.setExtension(extension);
        } else if (create) {
            seat.setExtension(null);
        }
        int maxConcurrent = Fc.isNull(seat.getMaxConcurrent()) ? DEFAULT_MAX_CONCURRENT : seat.getMaxConcurrent();
        JpowerAssert.isTrue(maxConcurrent >= MIN_MAX_CONCURRENT && maxConcurrent <= MAX_MAX_CONCURRENT,
                JpowerError.Business, "最大并发需在 " + MIN_MAX_CONCURRENT + "-" + MAX_MAX_CONCURRENT + " 之间");
        seat.setMaxConcurrent(maxConcurrent);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean changeStatus(Long id, SeatStatusEnum status) {
        JpowerAssert.notNull(status, JpowerError.Business, "状态不能为空");
        CallSeatDO seat = getById(id);
        JpowerAssert.notNull(seat, JpowerError.Business, "坐席不存在");
        seat.setStatus(status);
        return updateById(seat);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean bindExtension(Long id, String extension) {
        JpowerAssert.notEmpty(extension, JpowerError.Business, "分机号不能为空");
        String normalized = extension.trim();
        CallSeatDO seat = getById(id);
        JpowerAssert.notNull(seat, JpowerError.Business, "坐席不存在");
        JpowerAssert.notTrue(callSeatDao.existsExtension(normalized, id), JpowerError.Business,
                "分机号已被其他坐席占用：" + normalized);
        // TODO 分机落库需同步 Asterisk ps_aors / ps_auths / ps_endpoints，待接入 jpower-core-asterisk 后补齐
        seat.setExtension(normalized);
        return updateById(seat);
    }
}
