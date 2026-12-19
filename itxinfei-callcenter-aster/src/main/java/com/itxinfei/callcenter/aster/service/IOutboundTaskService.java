package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.dbs.entity.ivr.OutTaskDO;
import com.itxinfei.callcenter.aster.dbs.entity.trunk.CallTrunkDO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundCallbackPhoneVO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundImportResultVO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundPhoneImportVO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundPhoneQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundRouteOptionVO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundTaskPageVO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundTaskQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundTaskSaveVO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundTaskStatsVO;
import com.itxinfei.callcenter.aster.pojo.vo.task.PhoneListVO;
import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.platform.rsp.Pg;

import java.util.List;

/**
 * 外呼任务管理
 *
 * @author itxinfei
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

    OutboundImportResultVO importPhones(Long taskId, OutboundPhoneImportVO importVO);

    boolean removePhone(Long taskId, Long phoneId);

    /**
     * 预约回拨：往任务里加一条带预约拨打时间的号码。
     * <p>同任务同号码已有未拨打记录时只改预约时间，不重复建号。</p>
     */
    boolean addCallbackPhone(Long taskId, OutboundCallbackPhoneVO request);
}
