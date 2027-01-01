package com.itxinfei.callcenter.aster.dbs.dao.agent;

import cn.hutool.core.util.StrUtil;
import com.mybatisflex.core.update.UpdateWrapper;
import com.itxinfei.callcenter.aster.dbs.dao.agent.mapper.AgentProfileMapper;
import com.itxinfei.callcenter.aster.dbs.entity.agent.AgentProfileDO;
import com.itxinfei.callcenter.aster.pojo.SelectVO;
import com.itxinfei.callcenter.aster.pojo.vo.agent.AgentProfileListVO;
import com.itxinfei.callcenter.aster.pojo.vo.agent.AgentProfileQueryVO;
import com.itxinfei.callcenter.user.api.cache.UserCache;
import com.itxinfei.callcenter.user.api.dto.CoreUserDTO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.support.BaseDaoWrapper;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.page.PaginationContext;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.List;
import java.util.Set;

import static com.itxinfei.callcenter.aster.dbs.entity.agent.table.AgentProfileDOTableDef.AGENT_PROFILE_DO;

/**
 * 用户画像模版 Dao
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class AgentProfileDao extends CallcenterCrudService<AgentProfileMapper, AgentProfileDO> implements BaseDaoWrapper<AgentProfileDO> {

    /**
     * 填充创建人姓名
     *
     * @param vo 画像模版列表VO
     * @author itxinfei（心飞为你飞）
     **/
    private void build(AgentProfileListVO vo) {
        if (Fc.notNull(vo)) {
            if (Fc.notNull(vo.getCreateUser())) {
                CoreUserDTO user = UserCache.getById(vo.getCreateUser());
                if (Fc.notNull(user)) {
                    vo.setCreateUserName(StrUtil.blankToDefault(user.getNickName(), user.getLoginId()));
                }
            }
        }
    }

    /**
     * 画像模版分页（标题模糊、启用状态过滤，按创建时间倒序）
     *
     * @param query 查询条件
     * @return 分页实体列表
     **/
    public Pg<AgentProfileDO> page(AgentProfileQueryVO query) {
        return getMapper().pageAs(PaginationContext.page(),
                Wrappers.getQueryWrapper()
                        .like(AgentProfileDO::getTitle, query.getTitle(), Fc.isNotBlank(query.getTitle()))
                        .eq(AgentProfileDO::getEnabled, query.getEnabled(), Fc.notNull(query.getEnabled()))
                        .orderBy(AGENT_PROFILE_DO.CREATE_TIME.desc()), AgentProfileDO.class);
    }

    /**
     * 已启用画像模版下拉列表
     *
     * @return 下拉列表
     * @author itxinfei（心飞为你飞）
     **/
    public List<SelectVO> selectByEnable(Boolean enabled) {
        return super.listAs(Wrappers.getQueryWrapper()
                        .select(AGENT_PROFILE_DO.ID.as(SelectVO::getId),
                                AGENT_PROFILE_DO.TITLE.as(SelectVO::getName))
                .eq(AgentProfileDO::getEnabled, enabled, Fc.notNull(enabled))
                .orderBy(AGENT_PROFILE_DO.CREATE_TIME.desc()), SelectVO.class);
    }

    /**
     * 启用/停用画像模版
     *
     * @param id      画像模版ID
     * @param enabled 是否启用
     * @return 是否更新成功
     * @author itxinfei（心飞为你飞）
     **/
    public Boolean enable(Long id, Boolean enabled) {
        return super.update(UpdateWrapper.of(AgentProfileDO.class)
                        .set(AgentProfileDO::getEnabled, enabled).toEntity(),
                Wrappers.getQueryWrapper().eq(AgentProfileDO::getId, id));
    }

    public List<AgentProfileDO> listTemplateByIds(Set<Long> profileIds) {
        return super.list(Wrappers.getQueryWrapper().select(AgentProfileDO::getId, AgentProfileDO::getName, AgentProfileDO::getTemplate).in(AgentProfileDO::getId, profileIds));
    }
}
