package com.itxinfei.callcenter.resource.service;

import com.itxinfei.callcenter.resource.dbs.entity.ResourceSms;
import com.itxinfei.callcenter.platform.dbs.service.BaseService;

/**
 * 短信配置服务接口
 * <p>
 * 短信配置表服务类
 * </p>
 *
 * @author itxinfei
 */
public interface ResourceSmsService extends BaseService<ResourceSms> {

    /**
     * 通过code查询短信配置
     *
     * @author itxinfei
     * @param code 短信编码
     * @return TbResourceSms 短信配置实体
     */
    ResourceSms getByCode(String code);

}
