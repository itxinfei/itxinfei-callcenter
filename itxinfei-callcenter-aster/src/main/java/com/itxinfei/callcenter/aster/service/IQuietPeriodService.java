package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.dbs.entity.quiet.CallQuietPeriodDO;
import com.itxinfei.callcenter.aster.pojo.vo.quiet.CallQuietPeriodVO;

import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

/**
 * 租户禁呼时段服务（C1）
 *
 * @author itxinfei（心飞为你飞）
 */
public interface IQuietPeriodService {

    /**
     * 当前是否落在租户的禁呼时段内。未配置或未启用任何时段时返回 false（不拦截）。
     *
     * @param tenantCode 租户编码
     * @param now        待判定的时刻（由调用方按业务时区传入，便于测试）
     */
    boolean isQuietNow(String tenantCode, LocalTime now);

    /**
     * 命中的禁呼时段（出参口径，DEC-17）；无命中返回空。
     */
    Optional<CallQuietPeriodVO> currentQuietPeriod(String tenantCode, LocalTime now);

    /**
     * 当前租户的全部时段（含停用），按起点升序，供管理端列表展示（出参口径，DEC-17）。
     */
    List<CallQuietPeriodVO> list();

    /**
     * 新增时段；起点/终点必须为 HH:mm 或 HH:mm:ss，且不能相同。
     */
    boolean save(CallQuietPeriodDO period);

    /**
     * 编辑时段；不允许改成与自身冲突的非法时间。
     */
    boolean updatePeriod(CallQuietPeriodDO period);

    /**
     * 删除时段。
     */
    boolean delete(Long id);

    /**
     * 启用/停用时段；停用即不再参与判定。
     */
    boolean changeEnabled(Long id, Boolean enabled);
}
