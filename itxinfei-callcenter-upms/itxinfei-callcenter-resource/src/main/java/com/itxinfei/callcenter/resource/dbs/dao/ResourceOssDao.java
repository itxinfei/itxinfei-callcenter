package com.itxinfei.callcenter.resource.dbs.dao;

import com.itxinfei.callcenter.resource.dbs.dao.mapper.ResourceOssMapper;
import com.itxinfei.callcenter.resource.dbs.entity.ResourceOss;
import com.itxinfei.callcenter.system.api.dto.SelectDTO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.List;

/**
 * OSS配置管理
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class ResourceOssDao extends CallcenterCrudService<ResourceOssMapper, ResourceOss> {

    /**
     * 获取资源详情
     *
     * @author itxinfei（心飞为你飞）
     * @param code 编码
     * @return 资源详情
     **/
    public ResourceOss getByCode(String code) {
        return super.getOne(Wrappers.getQueryWrapper().eq(ResourceOss::getCode, code));
    }

    /**
     * 获取默认资源
     *
     * @author itxinfei（心飞为你飞）
     * @param storageType 存储类型
     * @return 资源详情
     **/
    public ResourceOss getDefaultByCode(String storageType) {
        if (Fc.isBlank(storageType)) {
            ResourceOss resourceOss = super.getOne(Wrappers.getQueryWrapper().eq(ResourceOss::getIsDefault, true).limit(1));
            if (resourceOss == null) {
                return super.getById(1L);
            }
            return resourceOss;
        }
        return getByCode(storageType);
    }

    /**
     * 查询选择列表
     *
     * @author itxinfei（心飞为你飞）
     * @return
     **/
    public List<SelectDTO> listCodeName() {
        return super.listAs(Wrappers.getQueryWrapper().select(ResourceOss::getCode, ResourceOss::getName), SelectDTO.class);
    }

}
