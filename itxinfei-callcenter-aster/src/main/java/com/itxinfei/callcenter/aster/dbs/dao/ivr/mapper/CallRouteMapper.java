package com.itxinfei.callcenter.aster.dbs.dao.ivr.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;
import com.itxinfei.callcenter.aster.dbs.entity.ivr.CallRouteDO;

@Mapper
public interface CallRouteMapper extends CallcenterBaseMapper<CallRouteDO> {

    /**
     * 读取原始流程 JSON，保留前端画布属性
     *
     * @param id 路由ID
     * @return 流程 JSON 文本
     */
    @Select("select flow from ivr_call_route where id = #{id} and delete_time = 0")
    String selectFlowText(@Param("id") Long id);

    /**
     * 只更新流程 JSON，避免类型转换丢失画布字段
     *
     * @param id       路由ID
     * @param flowText 流程 JSON 文本
     * @return 受影响行数
     */
    @Update("update ivr_call_route set flow = #{flowText}, update_time = now() where id = #{id} and delete_time = 0")
    int updateFlowText(@Param("id") Long id, @Param("flowText") String flowText);

    /**
     * 更新流程路由基础字段；不改 flow，也不依赖 updateById 的 null 忽略策略
     *
     * @param route 路由
     * @return 受影响行数
     */
    @Update("update ivr_call_route set route_code = #{routeCode}, route_name = #{routeName}, "
            + "calling_reg = #{callingReg}, called_reg = #{calledReg}, process = #{process}, "
            + "priority = #{priority}, status = #{status}, type = #{type}, update_time = now() "
            + "where id = #{id} and delete_time = 0")
    int updateMeta(CallRouteDO route);
}
