package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.constants.SeatStatusEnum;
import com.itxinfei.callcenter.aster.dbs.entity.seat.CallSeatDO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.ExtensionCredentialVO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.SeatQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.SeatVO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.SeatWorkbenchVO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.SipClientProfileVO;
import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.platform.rsp.Pg;

/**
 * 人工坐席服务
 *
 * @author itxinfei（心飞为你飞）
 */
public interface ICallSeatService extends BaseService<CallSeatDO> {

    Pg<SeatVO> page(SeatQueryVO query);

    /**
     * 坐席详情出参；不存在直接抛业务异常
     */
    SeatVO detail(Long id);

    boolean create(CallSeatDO seat);

    boolean updateSeat(CallSeatDO seat);

    /**
     * 绑定系统用户。与解绑对称的独立入口：换绑不经过编辑表单，避免误改分机等其他字段。
     */
    boolean bindUser(Long id, Long userId);

    /**
     * 解除与系统用户的绑定。实体更新忽略 null，解绑必须走这条显式路径。
     */
    boolean unbindUser(Long id);

    /**
     * 删除坐席，同时回收其分机在 Asterisk 的端点与认证
     */
    boolean delete(Long id);

    boolean changeStatus(Long id, SeatStatusEnum status);

    /**
     * 强制复位：仅用于坐席卡在「通话中」且实际已无通话的场景（CC-P2-02）。
     * 快照确认仍有真实通道时拒绝；目标只允许离线 / 空闲 / 话后处理。
     */
    boolean forceReset(Long id, SeatStatusEnum target);

    /**
     * 绑定分机并下发到 Asterisk，返回注册凭据
     */
    ExtensionCredentialVO bindExtension(Long id, String extension);

    /**
     * 重置分机密码，返回新凭据
     */
    ExtensionCredentialVO resetExtensionPassword(Long id);

    /**
     * 查询分机注册凭据
     */
    ExtensionCredentialVO getExtensionCredential(Long id);

    /**
     * 第三方客户端 / H5 接入配置：UDP 与 WebRTC 两套参数
     */
    SipClientProfileVO getSipClientProfile(Long id);

    /**
     * 工作台看板：坐席在岗状态、今日话务量、技能组队列人数
     */
    SeatWorkbenchVO board();

    /**
     * 签入：必须在离线状态且已绑定分机
     */
    boolean checkIn(Long id);

    /**
     * 签入并记住坐席这次选用的外呼线路；lineId 为空表示不指定，外呼时走系统兜底线路。
     */
    boolean checkIn(Long id, String lineId);

    /**
     * 签出：通话中不允许签出，签出后状态置离线
     */
    boolean checkOut(Long id);

    /**
     * 恢复空闲：小休或话后处理结束后回到空闲，其他状态不允许
     */
    boolean resume(Long id);
}
