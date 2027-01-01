package com.itxinfei.callcenter.resource.service;

import com.itxinfei.callcenter.resource.dbs.entity.ResourceSms;
import com.itxinfei.callcenter.resource.pojo.vo.ResourceSmsVO;
import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.mybatisflex.core.query.QueryWrapper;

/**
 * 短信配置服务接口
 * <p>
 * 短信配置表服务类
 * </p>
 *
 * @author itxinfei（心飞为你飞）
 */
public interface ResourceSmsService extends BaseService<ResourceSms> {

    /**
     * 通过code查询短信配置
     *
     * @author itxinfei（心飞为你飞）
     * @param code 短信编码
     * @return TbResourceSms 短信配置实体
     */
    ResourceSms getByCode(String code);

    /**
     * 分页查询（DEC-17 出参）
     *
     * @author itxinfei（心飞为你飞）
     * @param queryWrapper 查询条件
     * @return Pg&lt;ResourceSmsVO&gt; 分页结果
     */
    Pg<ResourceSmsVO> pgVO(QueryWrapper queryWrapper);

}
