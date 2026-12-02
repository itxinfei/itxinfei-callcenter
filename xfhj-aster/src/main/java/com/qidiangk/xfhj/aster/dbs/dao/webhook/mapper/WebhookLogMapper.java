package com.qidiangk.xfhj.aster.dbs.dao.webhook.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.qidiangk.xfhj.aster.dbs.entity.webhook.WebhookLogDO;
import com.qidiangk.xfhj.platform.dbs.config.annotation.NoSqlLog;
import com.qidiangk.xfhj.platform.dbs.mapper.JpowerBaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * Webhook 投递记录 Mapper
 *
 * @author 心飞
 */
@Mapper
public interface WebhookLogMapper extends JpowerBaseMapper<WebhookLogDO> {

    /**
     * 计数走框架实现，避免每次分页都退回 MP 默认逻辑。
     */
    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return JpowerBaseMapper.super.selectCountByQuery(queryWrapper);
    }
}
