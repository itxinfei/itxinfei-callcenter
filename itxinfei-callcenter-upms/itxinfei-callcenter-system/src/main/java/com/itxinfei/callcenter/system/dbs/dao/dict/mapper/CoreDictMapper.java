package com.itxinfei.callcenter.system.dbs.dao.dict.mapper;

import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;
import com.itxinfei.callcenter.system.dbs.entity.dict.CoreDict;
import com.itxinfei.callcenter.system.vo.DictVO;

import java.util.List;

/**
 * 字典数据访问映射器
 * 
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface CoreDictMapper extends CallcenterBaseMapper<CoreDict> {

    /**
     * 查询字典列表包含是否存在下级列表
     * 
     * @author itxinfei（心飞为你飞）
     * @param dict 查询条件
     * @return java.util.List<com.itxinfei.callcenter.system.vo.DictVo> 字典列表
     */
    List<DictVO> listByType(CoreDict dict);
}
