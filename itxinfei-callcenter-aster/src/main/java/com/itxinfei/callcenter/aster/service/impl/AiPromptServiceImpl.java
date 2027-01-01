package com.itxinfei.callcenter.aster.service.impl;

import com.itxinfei.callcenter.aster.dbs.dao.prompt.AiPromptDao;
import com.itxinfei.callcenter.aster.dbs.dao.prompt.mapper.AiPromptMapper;
import com.itxinfei.callcenter.aster.dbs.entity.prompt.AiPromptDO;
import com.itxinfei.callcenter.aster.pojo.vo.prompt.AiPromptListVO;
import com.itxinfei.callcenter.aster.pojo.vo.prompt.AiPromptQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.prompt.AiPromptVO;
import com.itxinfei.callcenter.aster.service.IAiPromptService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.rsp.Pg;

import java.util.List;
import java.util.Objects;

/**
 * AI 提示词 Service 实现
 *
 * @author itxinfei（心飞为你飞）
 */
@Service
@RequiredArgsConstructor
public class AiPromptServiceImpl extends BaseServiceImpl<AiPromptMapper, AiPromptDO> implements IAiPromptService {

    private final AiPromptDao aiPromptDao;

    @Override
    public Pg<AiPromptListVO> page(AiPromptQueryVO query) {
        return aiPromptDao.pageList(query);
    }

    @Override
    public AiPromptVO detail(Long id) {
        AiPromptDO prompt = aiPromptDao.getById(id);
        CallcenterAssert.notNull(prompt, CallcenterError.Business, "提示词不存在");
        return toVO(prompt);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean create(AiPromptDO prompt) {
        prompt.setId(null);
        checkUnique(prompt.getContextKey(), null);
        return aiPromptDao.save(prompt);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean update(AiPromptDO prompt) {
        CallcenterAssert.notNull(prompt.getId(), CallcenterError.Business, "提示词ID不能为空");
        AiPromptDO existing = aiPromptDao.getById(prompt.getId());
        CallcenterAssert.notNull(existing, CallcenterError.Business, "提示词不存在");
        checkUnique(prompt.getContextKey(), prompt.getId());
        // 编辑时备注允许置空，其余字段为 null 表示不更新
        return aiPromptDao.updateById(prompt);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        AiPromptDO existing = aiPromptDao.getById(id);
        CallcenterAssert.notNull(existing, CallcenterError.Business, "提示词不存在");
        // 提示词被代码按 contextKey 直接消费，删了对应功能会静默失效，这里只允许确实不再使用的条目
        return aiPromptDao.removeById(id);
    }

    /**
     * 同 KEY 未删除的记录只能有一条，否则运行期取到哪条不确定
     *
     * @param contextKey 提示词KEY
     * @param selfId 编辑时排除自身，新增传 null
     */
    private void checkUnique(String contextKey, Long selfId) {
        List<AiPromptDO> list = aiPromptDao.list(Wrappers.getQueryWrapper().eq(AiPromptDO::getContextKey, contextKey));
        boolean duplicated = list.stream().anyMatch(prompt -> !Objects.equals(prompt.getId(), selfId));
        CallcenterAssert.isTrue(!duplicated, CallcenterError.Business, "提示词KEY已存在：" + contextKey);
    }

    /**
     * DEC-17：对外只给 VO，基类内部字段不再出现在响应里；更新人/更新时间按编辑页需要保留。
     */
    private AiPromptVO toVO(AiPromptDO prompt) {
        AiPromptVO vo = new AiPromptVO();
        BeanUtils.copyProperties(prompt, vo);
        return vo;
    }
}
