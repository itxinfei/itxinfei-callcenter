package com.itxinfei.callcenter.aster.dbs.dao.variable;

import cn.hutool.core.util.StrUtil;
import com.itxinfei.callcenter.aster.dbs.dao.variable.mapper.VariableMapper;
import com.itxinfei.callcenter.aster.dbs.entity.variable.VariableDO;
import com.itxinfei.callcenter.aster.pojo.vo.variable.AgentVariableQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.variable.VariableListVO;
import com.itxinfei.callcenter.aster.pojo.vo.variable.VariableSelectVO;
import com.itxinfei.callcenter.common.enums.YN01Enum;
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
import java.util.Map;

import static com.itxinfei.callcenter.aster.dbs.entity.variable.table.VariableDOTableDef.VARIABLE_DO;

/**
 * 智能体变量 Dao
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CallVariableDao extends CallcenterCrudService<VariableMapper, VariableDO> implements BaseDaoWrapper<VariableDO> {

    /**
     * 填充创建人姓名
     *
     * @param vo 变量列表VO
     * @author itxinfei（心飞为你飞）
     **/
    private void build(VariableListVO vo) {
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
     * 变量分页列表（仅核心字段，不查询 headers/params/variable_info 大字段，含创建人姓名填充）
     *
     * @param map 查询条件
     * @return 分页列表
     * @author itxinfei（心飞为你飞）
     **/
    public Pg<VariableListVO> pageListVO(Map<String, Object> map) {
        Pg<VariableListVO> pg = getMapper().pageAs(PaginationContext.page(),
                Wrappers.getQueryWrapper(map)
                        .select(VARIABLE_DO.ID.as(VariableListVO::getId),
                                VARIABLE_DO.NAME.as(VariableListVO::getName),
                                VARIABLE_DO.URL.as(VariableListVO::getUrl),
                                VARIABLE_DO.METHOD.as(VariableListVO::getMethod),
                                VARIABLE_DO.STATUS.as(VariableListVO::getStatus),
                                VARIABLE_DO.CREATE_TIME.as(VariableListVO::getCreateTime),
                                VARIABLE_DO.CREATE_USER.as(VariableListVO::getCreateUser))
                        .orderBy(VariableDO::getCreateTime).desc(), VariableListVO.class);
        return pageConvert(pg, this::build);
    }

    /**
     * 变量分页列表（按名称模糊、启用状态过滤，含创建人姓名填充）
     *
     * @param query 查询条件
     * @return 分页列表
     **/
    public Pg<VariableListVO> page(AgentVariableQueryVO query) {
        Pg<VariableListVO> pg = getMapper().pageAs(PaginationContext.page(),
                Wrappers.getQueryWrapper()
                        .select(VARIABLE_DO.ID.as(VariableListVO::getId),
                                VARIABLE_DO.NAME.as(VariableListVO::getName),
                                VARIABLE_DO.URL.as(VariableListVO::getUrl),
                                VARIABLE_DO.METHOD.as(VariableListVO::getMethod),
                                VARIABLE_DO.STATUS.as(VariableListVO::getStatus),
                                VARIABLE_DO.CREATE_TIME.as(VariableListVO::getCreateTime),
                                VARIABLE_DO.CREATE_USER.as(VariableListVO::getCreateUser))
                        .like(VariableDO::getName, query.getName(), Fc.isNotBlank(query.getName()))
                        .eq(VariableDO::getStatus, query.getStatus(), Fc.notNull(query.getStatus()))
                        .orderBy(VARIABLE_DO.CREATE_TIME.desc()), VariableListVO.class);
        return pageConvert(pg, this::build);
    }

    /**
     * 已启用变量下拉列表（不分页，仅 id/name/variable_info 字段）
     *
     * @return 下拉列表
     * @author itxinfei（心飞为你飞）
     **/
    public List<VariableSelectVO> selectByEnable() {
        return super.listAs(Wrappers.getQueryWrapper()
                        .select(VARIABLE_DO.ID.as(VariableSelectVO::getId),
                                VARIABLE_DO.NAME.as(VariableSelectVO::getName),
                                VARIABLE_DO.VARIABLE_INFO.as(VariableSelectVO::getVariableInfo))
                .eq(VariableDO::getStatus, YN01Enum.Y.getValue())
                .orderBy(VARIABLE_DO.CREATE_TIME.desc()), VariableSelectVO.class);
    }
}
