package com.qidiangk.xfhj.aster.dbs.dao.webhook.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.qidiangk.xfhj.aster.dbs.entity.webhook.WebhookDO;
import com.qidiangk.xfhj.platform.dbs.config.annotation.NoSqlLog;
import com.qidiangk.xfhj.platform.dbs.mapper.JpowerBaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * Webhook 订阅 Mapper
 *
 * @author 心飞
 */
@Mapper
public interface WebhookMapper extends JpowerBaseMapper<WebhookDO> {

    /**
     * 计数走框架实现，避免每次分页都退回 MP 默认逻辑。
     */
    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return JpowerBaseMapper.super.selectCountByQuery(queryWrapper);
    }
}
