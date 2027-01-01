package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.dbs.entity.ivr.OutTaskDO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundCallbackPhoneVO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundImportResultVO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundPhoneImportVO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundPhoneQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundRouteOptionVO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundTaskPageVO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundTaskQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundTaskSaveVO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundTaskStatsVO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutTaskVO;
import com.itxinfei.callcenter.aster.pojo.vo.task.PhoneListVO;
import com.itxinfei.callcenter.aster.pojo.vo.trunk.TrunkVO;
import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.platform.rsp.Pg;

import java.util.List;

/**
 * 外呼任务管理
 *
 * @author itxinfei（心飞为你飞）
 */
public interface IOutboundTaskService extends BaseService<OutTaskDO> {

    Pg<OutboundTaskPageVO> page(OutboundTaskQueryVO query);

    /**
     * 取任务实体（含线路池与并发上限），供服务内部使用；对外出参请用 {@link #detailVO(Long)}。
     */
    OutTaskDO detail(Long id);

    /**
     * 任务详情出参，不带基类内部字段。
     */
    OutTaskVO detailVO(Long id);

    List<OutboundRouteOptionVO> listRoutes();

    /**
     * 可选外呼线路，只返回启用且支持呼出的中继。
     */
    List<TrunkVO> listTrunks();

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
     * <p>同任务同号码已有未拨打记录时只改约时间，不重复建号。</p>
     */
    boolean addCallbackPhone(Long taskId, OutboundCallbackPhoneVO request);
}
