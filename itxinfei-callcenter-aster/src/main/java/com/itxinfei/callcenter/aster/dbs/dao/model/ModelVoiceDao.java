package com.itxinfei.callcenter.aster.dbs.dao.model;

import com.itxinfei.callcenter.aster.dbs.dao.model.mapper.ModelVoiceMapper;
import com.itxinfei.callcenter.aster.dbs.entity.model.ModelVoiceDO;
import com.itxinfei.callcenter.aster.pojo.vo.model.ModelVoiceQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.voice.SelectVoiceVO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.support.BaseDaoWrapper;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.page.PaginationContext;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.List;
import java.util.Map;

import static com.itxinfei.callcenter.aster.dbs.entity.model.table.ModelVoiceDOTableDef.MODEL_VOICE_DO;

/**
 * 音色 Dao
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class ModelVoiceDao extends CallcenterCrudService<ModelVoiceMapper, ModelVoiceDO> implements BaseDaoWrapper<ModelVoiceDO> {


    public List<SelectVoiceVO> dropdown(Map<String, Object> map) {
        return super.listAs(Wrappers.getQueryWrapper(map)
                .select(MODEL_VOICE_DO.VOICE_ID.as(SelectVoiceVO::getId), MODEL_VOICE_DO.NAME.as(SelectVoiceVO::getName))
                .orderBy(ModelVoiceDO::getCreateTime).desc(), SelectVoiceVO.class);
    }

    public boolean removeByModelId(Long id) {
        return super.remove(Wrappers.getQueryWrapper().eq(ModelVoiceDO::getModelId, id));
    }

    /**
     * 音色分页列表：按模型、名称、创建类型筛选
     *
     * @param query 查询条件
     * @return 分页列表
     **/
    public Pg<ModelVoiceDO> page(ModelVoiceQueryVO query) {
        return getMapper().pageAs(PaginationContext.page(),
                Wrappers.getQueryWrapper()
                        .eq(ModelVoiceDO::getModelId, query.getModelId(), !Fc.isNull(query.getModelId()))
                        .like(ModelVoiceDO::getName, query.getName(), Fc.isNotBlank(query.getName()))
                        .eq(ModelVoiceDO::getCreateType, query.getCreateType(), !Fc.isNull(query.getCreateType()))
                        .orderBy(ModelVoiceDO::getCreateTime).desc(), ModelVoiceDO.class);
    }
}
