package com.itxinfei.callcenter.aster.dbs.dao.model;

import cn.hutool.core.util.StrUtil;
import com.mybatisflex.core.query.QueryColumn;
import com.itxinfei.callcenter.aster.dbs.dao.model.mapper.ModelMapper;
import com.itxinfei.callcenter.aster.dbs.entity.model.ModelDO;
import com.itxinfei.callcenter.aster.pojo.vo.SelectCodeVo;
import com.itxinfei.callcenter.aster.pojo.vo.model.CallModelListVO;
import com.itxinfei.callcenter.aster.pojo.vo.model.ModelQueryVO;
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

import static com.itxinfei.callcenter.aster.dbs.entity.model.table.ModelDOTableDef.MODEL_DO;

/**
 * 模型 Dao
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CallModelDao extends CallcenterCrudService<ModelMapper, ModelDO> implements BaseDaoWrapper<ModelDO> {

    /**
     * 填充创建人姓名
     *
     * @author itxinfei（心飞为你飞）
     * @param vo 模型列表VO
     **/
    private void build(CallModelListVO vo) {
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
     * 模型分页列表（仅核心字段，含创建人姓名填充）
     *
     * @author itxinfei（心飞为你飞）
     * @param map 查询条件
     * @return 分页列表
     **/
    public Pg<CallModelListVO> pageListVO(Map<String, Object> map) {
        Pg<CallModelListVO> pg = getMapper().pageAs(PaginationContext.page(),
                Wrappers.getQueryWrapper(map)
                        .select(MODEL_DO.ID.as(CallModelListVO::getId),
                                MODEL_DO.NAME.as(CallModelListVO::getName),
                                MODEL_DO.PROVIDER.as(CallModelListVO::getProvider),
                                MODEL_DO.TYPE.as(CallModelListVO::getType),
                                MODEL_DO.MODEL.as(CallModelListVO::getModel),
                                MODEL_DO.URL.as(CallModelListVO::getUrl),
                                MODEL_DO.CREATE_TIME.as(CallModelListVO::getCreateTime),
                                MODEL_DO.CREATE_USER.as(CallModelListVO::getCreateUser))
                        .orderBy(ModelDO::getCreateTime).desc(), CallModelListVO.class);
        return pageConvert(pg, this::build);
    }

    public List<SelectCodeVo> dropdown(Map<String, Object> map) {
        return super.listAs(Wrappers.getQueryWrapper(map)
                .select(MODEL_DO.ID, MODEL_DO.NAME, MODEL_DO.MODEL.as(SelectCodeVo::getCode))
                .orderBy(ModelDO::getCreateTime).desc(), SelectCodeVo.class);
    }

    /**
     * 模型分页列表（按名称/厂商/类型筛选，列表不返回 API Key）
     *
     * @param query 查询条件
     * @return 分页列表
     **/
    public Pg<CallModelListVO> pageListVO(ModelQueryVO query) {
        Pg<CallModelListVO> pg = getMapper().pageAs(PaginationContext.page(),
                Wrappers.getQueryWrapper()
                        .select(MODEL_DO.ID.as(CallModelListVO::getId),
                                MODEL_DO.NAME.as(CallModelListVO::getName),
                                MODEL_DO.PROVIDER.as(CallModelListVO::getProvider),
                                MODEL_DO.PROTOCOL.as(CallModelListVO::getProtocol),
                                MODEL_DO.TYPE.as(CallModelListVO::getType),
                                MODEL_DO.MODEL.as(CallModelListVO::getModel),
                                MODEL_DO.URL.as(CallModelListVO::getUrl),
                                new QueryColumn("prompt_price_per_1k").as(CallModelListVO::getPromptPricePer1k),
                                new QueryColumn("completion_price_per_1k").as(CallModelListVO::getCompletionPricePer1k),
                                MODEL_DO.CREATE_TIME.as(CallModelListVO::getCreateTime),
                                MODEL_DO.CREATE_USER.as(CallModelListVO::getCreateUser))
                        .like(ModelDO::getName, query.getName(), Fc.isNotBlank(query.getName()))
                        .eq(ModelDO::getProvider, query.getProvider(), Fc.isNotBlank(query.getProvider()))
                        .eq(ModelDO::getProtocol, query.getProtocol(), Fc.isNotBlank(query.getProtocol()))
                        .eq(ModelDO::getType, query.getType(), !Fc.isNull(query.getType()))
                        .orderBy(ModelDO::getCreateTime).desc(), CallModelListVO.class);
        return pageConvert(pg, this::build);
    }
}
