package com.itxinfei.callcenter.resource.dbs.dao;

import com.itxinfei.callcenter.resource.dbs.dao.mapper.ResourceFileGroupMapper;
import com.itxinfei.callcenter.resource.dbs.entity.ResourceFileGroupDO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;

import java.util.List;
import java.util.Map;

/**
 * 文件分组管理
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
@RequiredArgsConstructor
public class ResourceFileGroupDao extends CallcenterCrudService<ResourceFileGroupMapper, ResourceFileGroupDO> {

    /**
     * 查询文件分组
     *
     * @author itxinfei（心飞为你飞）
     * @param map 查询条件
     * @return List<ResourceFileGroupDO> 分页结果
     */
    public List<ResourceFileGroupDO> list(Map<String, Object> map) {
        return super.list(Wrappers.getQueryWrapper(map).orderBy(ResourceFileGroupDO::getCreateTime).desc());
    }

}
