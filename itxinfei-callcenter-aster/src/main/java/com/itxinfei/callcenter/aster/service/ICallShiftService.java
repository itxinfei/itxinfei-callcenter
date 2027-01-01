package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.dbs.entity.seat.CallShiftDO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.ShiftQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.ShiftVO;

import java.util.List;
import com.itxinfei.callcenter.platform.rsp.Pg;

/**
 * 坐席班次服务。
 *
 * @author itxinfei（心飞为你飞）
 */
public interface ICallShiftService {

    Pg<ShiftVO> page(ShiftQueryVO query);

    /** 启用中的班次，供排班下拉选择 */
    List<ShiftVO> listEnabled();

    boolean create(CallShiftDO shift);

    boolean updateShift(CallShiftDO shift);

    boolean delete(Long id);

    boolean changeEnabled(Long id, Boolean enabled);
}
