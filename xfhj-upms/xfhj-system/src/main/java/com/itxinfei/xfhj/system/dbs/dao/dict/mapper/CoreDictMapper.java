package com.itxinfei.xfhj.system.dbs.dao.dict.mapper;

import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.xfhj.platform.dbs.mapper.JpowerBaseMapper;
import com.itxinfei.xfhj.system.dbs.entity.dict.CoreDict;
import com.itxinfei.xfhj.system.vo.DictVO;

import java.util.List;

/**
 * 字典数据访问映射器
 * 
 * @author mr.g
 */
@Mapper
public interface CoreDictMapper extends JpowerBaseMapper<CoreDict> {

    /**
     * 查询字典列表包含是否存在下级列表
     * 
     * @author mr.g
     * @param dict 查询条件
     * @return java.util.List<com.itxinfei.xfhj.system.vo.DictVo> 字典列表
     */
    List<DictVO> listByType(CoreDict dict);
}
