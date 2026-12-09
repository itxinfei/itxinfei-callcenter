package com.itxinfei.xfhj.aster.service;

import com.itxinfei.xfhj.aster.dbs.entity.seat.CallShiftDO;
import com.itxinfei.xfhj.aster.pojo.vo.seat.ShiftQueryVO;

import java.util.List;
import com.itxinfei.xfhj.platform.rsp.Pg;

/**
 * 坐席班次服务。
 *
 * @author 心飞
 */
public interface ICallShiftService {

    Pg<CallShiftDO> page(ShiftQueryVO query);

    /** 启用中的班次，供排班下拉选择 */
    List<CallShiftDO> listEnabled();

    boolean create(CallShiftDO shift);

    boolean updateShift(CallShiftDO shift);

    boolean delete(Long id);

    boolean changeEnabled(Long id, Boolean enabled);
}
