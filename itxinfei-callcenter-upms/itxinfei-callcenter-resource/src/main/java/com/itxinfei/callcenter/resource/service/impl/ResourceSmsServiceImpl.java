package com.itxinfei.callcenter.resource.service.impl;

import com.itxinfei.callcenter.resource.dbs.dao.ResourceSmsDao;
import com.itxinfei.callcenter.resource.dbs.dao.mapper.ResourceSmsMapper;
import com.itxinfei.callcenter.resource.dbs.entity.ResourceSms;
import com.itxinfei.callcenter.resource.pojo.vo.ResourceSmsVO;
import com.itxinfei.callcenter.resource.service.ResourceSmsService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.mybatisflex.core.query.QueryWrapper;

/**
 * 短信配置服务实现类
 * <p>
 * 短信配置表服务实现类
 * </p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Service
@RequiredArgsConstructor
public class ResourceSmsServiceImpl extends BaseServiceImpl<ResourceSmsMapper, ResourceSms> implements ResourceSmsService {

    private final ResourceSmsDao resourceSmsDao;

    /**
     * 通过code查询短信配置
     *
     * @author itxinfei（心飞为你飞）
     * @param code 短信编码
     * @return TbResourceSms 短信配置实体
     */
    @Override
    public ResourceSms getByCode(String code) {
        return resourceSmsDao.getByCode(code);
    }

    /**
     * 分页查询（DEC-17 出参）
     */
    @Override
    public Pg<ResourceSmsVO> pgVO(QueryWrapper queryWrapper) {
        Pg<ResourceSms> pg = pg(queryWrapper);
        return Pg.of(pg.getTotal(), pg.getList().stream().map(this::toVO).toList());
    }

    private ResourceSmsVO toVO(ResourceSms row) {
        ResourceSmsVO vo = new ResourceSmsVO();
        BeanUtils.copyProperties(row, vo);
        return vo;
    }
}
