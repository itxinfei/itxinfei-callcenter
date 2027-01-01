package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.pojo.vo.ivr.IvrFlowDetailVO;
import com.itxinfei.callcenter.aster.pojo.vo.ivr.IvrFlowPageVO;
import com.itxinfei.callcenter.aster.pojo.vo.ivr.IvrFlowQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.ivr.IvrFlowSaveVO;
import com.itxinfei.callcenter.platform.rsp.Pg;

/**
 * IVR 流程编排服务
 *
 * @author itxinfei（心飞为你飞）
 */
public interface IIvrFlowService {

    /**
     * 流程路由分页
     *
     * @param query 查询条件
     * @return 分页结果
     */
    Pg<IvrFlowPageVO> page(IvrFlowQueryVO query);

    /**
     * 流程详情
     *
     * @param id 路由ID
     * @return 详情
     */
    IvrFlowDetailVO detail(Long id);

    /**
     * 新建流程
     *
     * @param saveVO 保存参数
     * @return 路由ID
     */
    Long create(IvrFlowSaveVO saveVO);

    /**
     * 编辑流程
     *
     * @param saveVO 保存参数
     * @return 是否成功
     */
    boolean update(IvrFlowSaveVO saveVO);

    /**
     * 启停流程
     *
     * @param id     路由ID
     * @param status 是否启用
     * @return 是否成功
     */
    boolean changeStatus(Long id, Boolean status);

    /**
     * 删除流程
     *
     * @param id 路由ID
     * @return 是否成功
     */
    boolean delete(Long id);
}
