package com.itxinfei.callcenter.aster.dbs.dao.prompt.mapper;

import com.itxinfei.callcenter.aster.dbs.entity.prompt.AiPromptDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

/**
 * AI 提示词 Mapper
 *
 * @author 心飞
 */
@Mapper
public interface AiPromptMapper extends CallcenterBaseMapper<AiPromptDO> {
}
