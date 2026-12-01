package com.qidiangk.xfhj.resource.dbs.dao;

import com.qidiangk.xfhj.resource.dbs.dao.mapper.ResourceSmsMapper;
import com.qidiangk.xfhj.resource.dbs.entity.ResourceSms;
import org.springframework.stereotype.Repository;
import com.qidiangk.xfhj.platform.dbs.service.JpowerServiceImpl;
import com.qidiangk.xfhj.platform.dbs.support.Wrappers;

/**
* <p>
 * 短信配置表 数据类
 * </p>
*
* @author mr.g
*/
@Repository
public class ResourceSmsDao extends JpowerServiceImpl<ResourceSmsMapper, ResourceSms> {

    /**
     * 通过编号获取
     * @author mr.g
     * @param code 编号
     * @return 短信资源
     **/
    public ResourceSms getByCode(String code) {
        return super.getOne(Wrappers.getQueryWrapper().eq(ResourceSms::getCode, code));
    }
}
