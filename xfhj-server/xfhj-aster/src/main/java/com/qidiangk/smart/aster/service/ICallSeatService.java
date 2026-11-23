package com.qidiangk.smart.aster.service;

import com.qidiangk.smart.aster.constants.SeatStatusEnum;
import com.qidiangk.smart.aster.dbs.entity.seat.CallSeatDO;
import com.qidiangk.smart.aster.pojo.vo.seat.ExtensionCredentialVO;
import com.qidiangk.smart.aster.pojo.vo.seat.SeatQueryVO;
import top.jpower.core.dbs.service.BaseService;
import top.jpower.core.util.rsp.Pg;

/**
 * 人工坐席服务
 *
 * @author 心飞
 */
public interface ICallSeatService extends BaseService<CallSeatDO> {

    Pg<CallSeatDO> page(SeatQueryVO query);

    boolean create(CallSeatDO seat);

    boolean updateSeat(CallSeatDO seat);

    /**
     * 删除坐席，同时回收其分机在 Asterisk 的端点与认证
     */
    boolean delete(Long id);

    boolean changeStatus(Long id, SeatStatusEnum status);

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
}
