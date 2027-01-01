package com.itxinfei.callcenter.aster.dbs.dao.prompt;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.aster.dbs.dao.prompt.mapper.AiPromptMapper;
import com.itxinfei.callcenter.aster.dbs.entity.prompt.AiPromptDO;
import com.itxinfei.callcenter.aster.pojo.vo.prompt.AiPromptListVO;
import com.itxinfei.callcenter.aster.pojo.vo.prompt.AiPromptQueryVO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.page.PaginationContext;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.support.BaseDaoWrapper;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.BeanUtil;

import java.util.List;
import java.util.stream.Collectors;

/**
 * AI 提示词 Dao
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class AiPromptDao extends CallcenterCrudService<AiPromptMapper, AiPromptDO> implements BaseDaoWrapper<AiPromptDO> {

    /** 列表摘要长度：够看清用途即可，全文走详情 */
    private static final int SUMMARY_LENGTH = 120;

    /**
     * 分页列表（带内容摘要）
     *
     * @param query 查询条件
     * @return 分页列表
     */
    public Pg<AiPromptListVO> pageList(AiPromptQueryVO query) {
        QueryWrapper wrapper = new QueryWrapper();
        if (query != null) {
            if (query.getContextKey() != null && !query.getContextKey().isBlank()) {
                wrapper.and("context_key like ?", "%" + query.getContextKey().trim() + "%");
            }
            if (query.getNote() != null && !query.getNote().isBlank()) {
                wrapper.and("note like ?", "%" + query.getNote().trim() + "%");
            }
        }
        wrapper.orderBy("update_time desc");
        Pg<AiPromptDO> page = getMapper().page(PaginationContext.page(), wrapper);
        List<AiPromptListVO> list = page.getList().stream()
                .map(this::toListVO)
                .collect(Collectors.toList());
        return Pg.of(page.getTotal(), list);
    }

    private AiPromptListVO toListVO(AiPromptDO prompt) {
        AiPromptListVO vo = BeanUtil.copyProperties(prompt, AiPromptListVO.class);
        if (vo != null) {
            vo.setContentSummary(summaryOf(prompt.getContent()));
        }
        return vo;
    }

    /**
     * 压缩换行后截断，列表不带全文
     *
     * @param content 原始内容
     * @return 摘要
     */
    public static String summaryOf(String content) {
        if (content == null) {
            return "";
        }
        String flat = content.replaceAll("\s+", " ").trim();
        return flat.length() <= SUMMARY_LENGTH ? flat : flat.substring(0, SUMMARY_LENGTH) + "…";
    }
}
