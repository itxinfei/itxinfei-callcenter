package com.qidiangk.smart.aster.service;

import com.qidiangk.smart.aster.dbs.entity.ivr.OutTaskDO;
import com.qidiangk.smart.aster.dbs.entity.trunk.CallTrunkDO;
import com.qidiangk.smart.aster.pojo.vo.outbound.OutboundPhoneImportVO;
import com.qidiangk.smart.aster.pojo.vo.outbound.OutboundPhoneQueryVO;
import com.qidiangk.smart.aster.pojo.vo.outbound.OutboundRouteOptionVO;
import com.qidiangk.smart.aster.pojo.vo.outbound.OutboundTaskPageVO;
import com.qidiangk.smart.aster.pojo.vo.outbound.OutboundTaskQueryVO;
import com.qidiangk.smart.aster.pojo.vo.outbound.OutboundTaskSaveVO;
import com.qidiangk.smart.aster.pojo.vo.outbound.OutboundTaskStatsVO;
import com.qidiangk.smart.aster.pojo.vo.task.PhoneListVO;
import top.jpower.core.dbs.service.BaseService;
import top.jpower.core.util.rsp.Pg;

import java.util.List;

/**
 * 外呼任务管理
 *
 * @author 心飞
 */
public interface IOutboundTaskService extends BaseService<OutTaskDO> {

    Pg<OutboundTaskPageVO> page(OutboundTaskQueryVO query);

    OutTaskDO detail(Long id);

    List<OutboundRouteOptionVO> listRoutes();

    List<CallTrunkDO> listTrunks();

    boolean create(OutboundTaskSaveVO task);

    boolean updateTask(OutboundTaskSaveVO task);

    boolean delete(Long id);

    boolean start(Long id);

    boolean pause(Long id);

    boolean finish(Long id);

    OutboundTaskStatsVO stats(Long id);

    Pg<PhoneListVO> phones(Long taskId, OutboundPhoneQueryVO query);

    int importPhones(Long taskId, OutboundPhoneImportVO importVO);

    boolean removePhone(Long taskId, Long phoneId);
}
