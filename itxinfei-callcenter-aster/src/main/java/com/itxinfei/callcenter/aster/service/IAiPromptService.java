package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.dbs.entity.prompt.AiPromptDO;
import com.itxinfei.callcenter.aster.pojo.vo.prompt.AiPromptListVO;
import com.itxinfei.callcenter.aster.pojo.vo.prompt.AiPromptQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.prompt.AiPromptVO;
import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.platform.rsp.Pg;

/**
 * AI 提示词 Service
 *
 * @author itxinfei（心飞为你飞）
 */
public interface IAiPromptService extends BaseService<AiPromptDO> {

    /** 分页列表，只带内容摘要 */
    Pg<AiPromptListVO> page(AiPromptQueryVO query);

    /** 详情，含提示词全文，供编辑回填；出参为 {@link AiPromptVO}（DEC-17：不再裸返实体） */
    AiPromptVO detail(Long id);

    boolean create(AiPromptDO prompt);

    boolean update(AiPromptDO prompt);

    boolean delete(Long id);
}
