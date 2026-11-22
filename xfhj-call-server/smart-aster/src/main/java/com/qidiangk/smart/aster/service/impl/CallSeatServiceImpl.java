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

    private final CallSeatDao callSeatDao;

    @Override
    public Pg<CallSeatDO> page(SeatQueryVO query) {
        return callSeatDao.page(query);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean create(CallSeatDO seat) {
        JpowerAssert.notTrue(callSeatDao.existsSeatNo(seat.getSeatNo(), null), JpowerError.Business, "工号已存在");
        if (Fc.isNull(seat.getStatus())) {
            seat.setStatus(SeatStatusEnum.OFFLINE);
        }
        if (Fc.isNull(seat.getEnabled())) {
            seat.setEnabled(Boolean.TRUE);
        }
        if (Fc.isNull(seat.getMaxConcurrent())) {
            seat.setMaxConcurrent(1);
        }
        return save(seat);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateSeat(CallSeatDO seat) {
        JpowerAssert.notNull(seat.getId(), JpowerError.Business, "坐席ID不能为空");
        JpowerAssert.notNull(getById(seat.getId()), JpowerError.Business, "坐席不存在");
        JpowerAssert.notTrue(callSeatDao.existsSeatNo(seat.getSeatNo(), seat.getId()), JpowerError.Business, "工号已存在");
        return updateById(seat);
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
        CallSeatDO seat = getById(id);
        JpowerAssert.notNull(seat, JpowerError.Business, "坐席不存在");
        // TODO 分机落库需同步 Asterisk ps_aors / ps_auths / ps_endpoints，待接入 jpower-core-asterisk 后补齐
        seat.setExtension(extension);
        return updateById(seat);
    }
}
