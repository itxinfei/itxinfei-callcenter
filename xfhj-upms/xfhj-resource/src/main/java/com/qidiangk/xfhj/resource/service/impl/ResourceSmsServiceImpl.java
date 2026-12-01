package com.qidiangk.xfhj.resource.service.impl;

import com.qidiangk.xfhj.resource.dbs.dao.ResourceSmsDao;
import com.qidiangk.xfhj.resource.dbs.dao.mapper.ResourceSmsMapper;
import com.qidiangk.xfhj.resource.dbs.entity.ResourceSms;
import com.qidiangk.xfhj.resource.service.ResourceSmsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.qidiangk.xfhj.platform.dbs.service.impl.BaseServiceImpl;

/**
 * 短信配置服务实现类
 * <p>
 * 短信配置表服务实现类
 * </p>
 *
 * @author mr.g
 */
@Service
@RequiredArgsConstructor
public class ResourceSmsServiceImpl extends BaseServiceImpl<ResourceSmsMapper, ResourceSms> implements ResourceSmsService {

    private final ResourceSmsDao resourceSmsDao;

    /**
     * 通过code查询短信配置
     *
     * @author mr.g
     * @param code 短信编码
     * @return TbResourceSms 短信配置实体
     */
    @Override
    public ResourceSms getByCode(String code) {
        return resourceSmsDao.getByCode(code);
    }
}
