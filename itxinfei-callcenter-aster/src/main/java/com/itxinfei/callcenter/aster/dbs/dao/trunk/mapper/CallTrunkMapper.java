package com.itxinfei.callcenter.aster.dbs.dao.trunk.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.aster.dbs.entity.trunk.CallTrunkDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Update;
import com.itxinfei.callcenter.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

/**
 * 中继 Mapper
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface CallTrunkMapper extends CallcenterBaseMapper<CallTrunkDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return CallcenterBaseMapper.super.selectCountByQuery(queryWrapper);
    }

    /**
     * 全字段更新：可空字段（线路号码、认证信息、From、前缀、描述）需要支持清空，
     * {@code updateById} 会忽略 null，切换对接方式时会残留旧密码等数据。
     */
    @Update("""
            UPDATE call_trunk SET
                name = #{name},
                trunk_type = #{trunkType.value},
                connect_type = #{connectType.value},
                host = #{host},
                port = #{port},
                transport = #{transport},
                line_number = #{lineNumber,jdbcType=VARCHAR},
                auth_username = #{authUsername,jdbcType=VARCHAR},
                auth_password = #{authPassword,jdbcType=VARCHAR},
                from_user = #{fromUser,jdbcType=VARCHAR},
                from_domain = #{fromDomain,jdbcType=VARCHAR},
                prefix = #{prefix,jdbcType=VARCHAR},
                add_zero = #{addZero},
                max_contacts = #{maxContacts},
                wait_answer_seconds = #{waitAnswerSeconds},
                description = #{description,jdbcType=VARCHAR},
                enabled = #{enabled}
            WHERE id = #{id} AND delete_time = 0
            """)
    int updateAllFields(CallTrunkDO trunk);
}
