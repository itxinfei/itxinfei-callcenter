package com.itxinfei.callcenter.resource.service.impl;

import com.itxinfei.callcenter.resource.dbs.dao.ResourceOssDao;
import com.itxinfei.callcenter.resource.dbs.dao.mapper.ResourceOssMapper;
import com.itxinfei.callcenter.resource.dbs.entity.ResourceOss;
import com.itxinfei.callcenter.resource.pojo.vo.ResourceOssVO;
import com.itxinfei.callcenter.resource.service.ResourceOssService;
import com.itxinfei.callcenter.system.api.dto.SelectDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.mybatisflex.core.query.QueryWrapper;

import java.util.List;

/**
 * 对象存储服务实现类
 * <p>
 * 提供对象存储服务的具体实现
 * </p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Service
@RequiredArgsConstructor
public class ResourceOssServiceImpl extends BaseServiceImpl<ResourceOssMapper, ResourceOss> implements ResourceOssService {

    private final ResourceOssDao resourceOssDao;

    /**
     * 获取编码名称列表
     *
     * @author itxinfei（心飞为你飞）
     * @return List<SelectVO> 编码名称列表
     */
    @Override
    public List<SelectDTO> listCodeName() {
        return resourceOssDao.listCodeName();
    }

    /**
     * 设置默认
     *
     * @author itxinfei（心飞为你飞）
     * @param id 编码
     * @return Boolean 是否成功
     */
    @Override
    public Boolean setDefault(Long id) {
        resourceOssDao.updateChain().set(ResourceOss::getIsDefault, false).update();
        return resourceOssDao.updateChain().set(ResourceOss::getIsDefault, true).eq(ResourceOss::getId, id).update();
    }

    /**
     * 分页查询（DEC-17 出参）
     */
    @Override
    public Pg<ResourceOssVO> pgVO(QueryWrapper queryWrapper) {
        Pg<ResourceOss> pg = pg(queryWrapper);
        return Pg.of(pg.getTotal(), pg.getList().stream().map(this::toVO).toList());
    }

    private ResourceOssVO toVO(ResourceOss row) {
        ResourceOssVO vo = new ResourceOssVO();
        BeanUtils.copyProperties(row, vo);
        return vo;
    }
}
