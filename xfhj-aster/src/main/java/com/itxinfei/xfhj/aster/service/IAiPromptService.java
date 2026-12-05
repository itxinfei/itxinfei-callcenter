package com.itxinfei.xfhj.aster.service;

import com.itxinfei.xfhj.aster.dbs.entity.prompt.AiPromptDO;
import com.itxinfei.xfhj.aster.pojo.vo.prompt.AiPromptListVO;
import com.itxinfei.xfhj.aster.pojo.vo.prompt.AiPromptQueryVO;
import com.itxinfei.xfhj.platform.dbs.service.BaseService;
import com.itxinfei.xfhj.platform.rsp.Pg;

/**
 * AI 提示词 Service
 *
 * @author 心飞
 */
public interface IAiPromptService extends BaseService<AiPromptDO> {

    /** 分页列表，只带内容摘要 */
    Pg<AiPromptListVO> page(AiPromptQueryVO query);

    /** 详情，含提示词全文，供编辑回填 */
    AiPromptDO detail(Long id);

    boolean create(AiPromptDO prompt);

    boolean update(AiPromptDO prompt);

    boolean delete(Long id);
}
