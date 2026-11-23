package com.qidiangk.xfhj.aster.service.impl;

import com.mybatisflex.core.query.QueryWrapper;
import com.qidiangk.xfhj.aster.dbs.dao.agent.CallAgentDao;
import com.qidiangk.xfhj.aster.dbs.dao.model.CallModelDao;
import com.qidiangk.xfhj.aster.dbs.dao.model.ModelVoiceDao;
import com.qidiangk.xfhj.aster.dbs.dao.model.mapper.ModelMapper;
import com.qidiangk.xfhj.aster.dbs.entity.agent.AgentDO;
import com.qidiangk.xfhj.aster.dbs.entity.model.ModelDO;
import com.qidiangk.xfhj.aster.dbs.entity.model.ModelVoiceDO;
import com.qidiangk.xfhj.aster.pojo.vo.SelectCodeVo;
import com.qidiangk.xfhj.aster.pojo.vo.model.CallModelListVO;
import com.qidiangk.xfhj.aster.pojo.vo.model.ModelQueryVO;
import com.qidiangk.xfhj.aster.service.ICallModelService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import top.jpower.core.dbs.service.impl.BaseServiceImpl;
import top.jpower.core.dbs.support.Wrappers;
import top.jpower.core.exception.enums.JpowerError;
import top.jpower.core.exception.throwable.JpowerAssert;
import top.jpower.core.util.rsp.Pg;
import top.jpower.core.util.utils.Fc;

import java.util.List;
import java.util.Map;

/**
 * 模型配置 Service 实现
 *
 * @author 心飞
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CallModelServiceImpl extends BaseServiceImpl<ModelMapper, ModelDO> implements ICallModelService {

    private final CallModelDao callModelDao;
    private final CallAgentDao callAgentDao;
    private final ModelVoiceDao modelVoiceDao;

    @Override
    public Pg<CallModelListVO> page(ModelQueryVO query) {
        return callModelDao.pageListVO(query);
    }

    @Override
    public ModelDO detail(Long id) {
        JpowerAssert.notNull(id, JpowerError.Business, "模型ID不能为空");
        ModelDO model = getById(id);
        JpowerAssert.notNull(model, JpowerError.Business, "模型不存在");
        return model;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean create(ModelDO model) {
        model.setId(null);
        normalize(model);
        checkUnique(model.getName(), null);
        return save(model);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean update(ModelDO model) {
        JpowerAssert.notNull(model.getId(), JpowerError.Business, "模型ID不能为空");
        ModelDO existing = getById(model.getId());
        JpowerAssert.notNull(existing, JpowerError.Business, "模型不存在");
        normalize(model);
        checkUnique(model.getName(), model.getId());
        return updateById(model);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        ModelDO existing = getById(id);
        JpowerAssert.notNull(existing, JpowerError.Business, "模型不存在");

        List<AgentDO> agents = callAgentDao.list(Wrappers.getQueryWrapper().eq(AgentDO::getModelId, id));
        JpowerAssert.isTrue(agents.isEmpty(), JpowerError.Business,
                "还有 " + agents.size() + " 个智能体在使用该模型，请先调整智能体模型");

        List<ModelVoiceDO> voices = modelVoiceDao.list(Wrappers.getQueryWrapper().eq(ModelVoiceDO::getModelId, id));
        JpowerAssert.isTrue(voices.isEmpty(), JpowerError.Business,
                "该模型下还有 " + voices.size() + " 个音色，请先删除音色");

        return removeById(id);
    }

    @Override
    public List<SelectCodeVo> dropdown() {
        return callModelDao.dropdown(Map.of());
    }

    private void normalize(ModelDO model) {
        model.setName(Fc.isBlank(model.getName()) ? null : model.getName().trim());
        model.setProvider(Fc.isBlank(model.getProvider()) ? null : model.getProvider().trim());
        model.setModel(Fc.isBlank(model.getModel()) ? null : model.getModel().trim());
        model.setApiKey(Fc.isBlank(model.getApiKey()) ? null : model.getApiKey().trim());
        String url = Fc.isBlank(model.getUrl()) ? null : model.getUrl().trim();
        JpowerAssert.notNull(url, JpowerError.Business, "模型地址不能为空");
        JpowerAssert.isTrue(url.matches("^(https?|wss?)://.*"), JpowerError.Business,
                "模型地址必须是 http(s):// 或 ws(s):// 开头");
        model.setUrl(url);
    }

    private void checkUnique(String name, Long excludeId) {
        QueryWrapper wrapper = Wrappers.getQueryWrapper().eq(ModelDO::getName, name);
        if (Fc.notNull(excludeId)) {
            wrapper.ne(ModelDO::getId, excludeId);
        }
        JpowerAssert.isTrue(callModelDao.list(wrapper).isEmpty(), JpowerError.Business,
                "模型名称已存在：" + name);
    }
}
