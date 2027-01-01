package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.dbs.entity.agent.AgentProfileDO;
import com.itxinfei.callcenter.aster.pojo.vo.agent.AgentProfileQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.agent.AgentProfileVO;
import com.itxinfei.callcenter.aster.pojo.vo.agent.ProfilePreviewDTO;
import com.itxinfei.callcenter.aster.pojo.vo.agent.ProfilePreviewVO;
import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.platform.rsp.Pg;

/**
 * 用户画像模版 Service
 *
 * @author itxinfei（心飞为你飞）
 */
public interface IAgentProfileService extends BaseService<AgentProfileDO> {

    /**
     * 画像模版分页
     *
     * @param query 查询条件
     * @return 分页列表
     */
    Pg<AgentProfileVO> page(AgentProfileQueryVO query);

    /**
     * 画像模版详情
     *
     * @param id 模版ID
     * @return 模版配置（已按白名单出参）
     */
    AgentProfileVO detail(Long id);

    /**
     * 新增画像模版
     *
     * @param profile 模版配置
     * @return 是否保存成功
     */
    boolean create(AgentProfileDO profile);

    /**
     * 编辑画像模版，全字段覆盖
     *
     * @param profile 模版配置
     * @return 是否更新成功
     */
    boolean update(AgentProfileDO profile);

    /**
     * 删除画像模版（软删）
     *
     * @param id 模版ID
     * @return 是否删除成功
     */
    boolean delete(Long id);

    /**
     * 启用/停用画像模版
     *
     * @param id      模版ID
     * @param enabled 是否启用
     * @return 是否更新成功
     */
    boolean changeEnabled(Long id, Boolean enabled);

    /**
     * 渲染预览：用样例变量把模版正文渲染一遍，取不到的占位符按运行期口径显示「无」
     *
     * @param id  画像模版ID
     * @param dto 样例变量
     * @return 渲染结果与未解析占位符
     */
    ProfilePreviewVO preview(Long id, ProfilePreviewDTO dto);
}
