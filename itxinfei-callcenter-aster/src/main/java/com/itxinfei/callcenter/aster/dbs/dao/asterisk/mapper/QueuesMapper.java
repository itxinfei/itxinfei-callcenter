package com.itxinfei.callcenter.aster.dbs.dao.asterisk.mapper;

import com.itxinfei.callcenter.aster.dbs.entity.asterisk.QueuesDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

@Mapper
public interface QueuesMapper extends CallcenterBaseMapper<QueuesDO> {

    /**
     * 租户归属显式落库。
     * <p>
     * MyBatis-Flex 的通用 update 不会把继承来的 tenant_code 写进 SET，跨租户代维时
     * 队列会被当前请求租户覆盖，所以这里单独更新。
     */
    @Update("UPDATE queues SET tenant_code = #{tenantCode} WHERE name = #{name}")
    int updateTenantCode(@Param("name") String name, @Param("tenantCode") String tenantCode);

}
