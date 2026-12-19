package com.itxinfei.callcenter.resource.service;

import com.itxinfei.callcenter.resource.dbs.entity.ResourceOss;
import com.itxinfei.callcenter.system.api.dto.SelectDTO;
import com.itxinfei.callcenter.platform.dbs.service.BaseService;

import java.util.List;

/**
 * 对象存储服务接口
 * <p>
 * 提供对象存储相关的服务方法
 * </p>
 *
 * @author itxinfei
 */
public interface ResourceOssService extends BaseService<ResourceOss> {

    /**
     * 获取编码名称列表
     *
     * @author itxinfei
     * @return List<SelectVO> 编码名称列表
     */
    List<SelectDTO> listCodeName();

    /**
     * 设置默认
     *
     * @author itxinfei
     * @param id 编码
     * @return Boolean 是否成功
     */
    Boolean setDefault(Long id);
}
