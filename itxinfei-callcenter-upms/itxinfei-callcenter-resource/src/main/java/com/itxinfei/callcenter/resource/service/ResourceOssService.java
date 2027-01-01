package com.itxinfei.callcenter.resource.service;

import com.itxinfei.callcenter.resource.dbs.entity.ResourceOss;
import com.itxinfei.callcenter.resource.pojo.vo.ResourceOssVO;
import com.itxinfei.callcenter.system.api.dto.SelectDTO;
import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.mybatisflex.core.query.QueryWrapper;

import java.util.List;

/**
 * 对象存储服务接口
 * <p>
 * 提供对象存储相关的服务方法
 * </p>
 *
 * @author itxinfei（心飞为你飞）
 */
public interface ResourceOssService extends BaseService<ResourceOss> {

    /**
     * 获取编码名称列表
     *
     * @author itxinfei（心飞为你飞）
     * @return List<SelectVO> 编码名称列表
     */
    List<SelectDTO> listCodeName();

    /**
     * 设置默认
     *
     * @author itxinfei（心飞为你飞）
     * @param id 编码
     * @return Boolean 是否成功
     */
    Boolean setDefault(Long id);

    /**
     * 分页查询（DEC-17 出参）
     *
     * @author itxinfei（心飞为你飞）
     * @param queryWrapper 查询条件
     * @return Pg&lt;ResourceOssVO&gt; 分页结果
     */
    Pg<ResourceOssVO> pgVO(QueryWrapper queryWrapper);
}
