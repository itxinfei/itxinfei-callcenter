package com.itxinfei.callcenter.aster.dbs.dao.webhook.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.aster.dbs.entity.webhook.WebhookDO;
import com.itxinfei.callcenter.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * Webhook 订阅 Mapper
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface WebhookMapper extends CallcenterBaseMapper<WebhookDO> {

    /**
     * 计数走框架实现，避免每次分页都退回 MP 默认逻辑。
     */
    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return CallcenterBaseMapper.super.selectCountByQuery(queryWrapper);
    }
}
