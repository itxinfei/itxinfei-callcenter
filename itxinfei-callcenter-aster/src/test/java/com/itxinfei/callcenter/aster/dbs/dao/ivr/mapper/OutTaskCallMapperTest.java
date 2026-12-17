package com.itxinfei.callcenter.aster.dbs.dao.ivr.mapper;

import org.apache.ibatis.annotations.Update;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 「拨打中」占用回收语句的契约测试。
 * <p>该语句是注解 SQL，本模块没有数据库集成测试环境，无法真正执行；这里直接校验语句文本，
 * 锁住已确认的缺陷口径：status=2 且 call_time 为空的记录必须能被回收，同时 call_time 有值时
 * 仍然只能回收超过阈值的记录，不能误放正在呼叫的号码。</p>
 */
class OutTaskCallMapperTest {

    /** 取出回收语句并压平空白，便于按关键字断言 */
    private String recoverSql() throws NoSuchMethodException {
        Update update = OutTaskCallMapper.class
                .getMethod("recoverStalePlaying", LocalDateTime.class)
                .getAnnotation(Update.class);
        return Arrays.stream(update.value())
                .collect(Collectors.joining(" "))
                .replaceAll("\\s+", " ");
    }

    @Test
    void recoverReleasesPlayingRecordWithNullCallTime() throws Exception {
        String sql = recoverSql();

        assertTrue(sql.contains("status = 2"), "只能回收拨打中的记录：" + sql);
        assertTrue(sql.contains("call_time IS NULL"), "call_time 为空的异常占用必须能回收：" + sql);
        assertTrue(sql.contains("call_time < #{threshold}"), "call_time 有值时仍要按阈值判断：" + sql);
        assertTrue(sql.contains("call_result = 9999"), "异常回收要写入统一结果码：" + sql);
        assertFalse(sql.contains("call_time IS NOT NULL"), "不能再把 call_time 为空挡在回收范围外：" + sql);
    }
}
