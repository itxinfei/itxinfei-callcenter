package com.itxinfei.callcenter.system.service.org.impl;

import cn.hutool.core.lang.tree.Tree;
import cn.hutool.core.util.NumberUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import com.itxinfei.callcenter.common.constants.CacheNames;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.redis.cache.CacheUtil;
import com.itxinfei.callcenter.platform.constants.CallcenterConstants;
import com.itxinfei.callcenter.platform.constants.StringPool;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.util.StringUtil;
import com.itxinfei.callcenter.system.dbs.dao.org.CoreOrgDao;
import com.itxinfei.callcenter.system.dbs.dao.org.mapper.CoreOrgMapper;
import com.itxinfei.callcenter.system.dbs.entity.org.CoreOrg;
import com.itxinfei.callcenter.system.service.org.CoreOrgService;
import com.itxinfei.callcenter.system.vo.OrgVO;

import java.util.List;
import java.util.Map;

import static com.itxinfei.callcenter.common.constants.ServiceCodeConstants.CODE_EXIST;

/**
 * 组织机构服务实现
 * 
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CoreOrgServiceImpl extends BaseServiceImpl<CoreOrgMapper, CoreOrg> implements CoreOrgService {

    private final CoreOrgDao coreOrgDao;

    @Override
    public List<OrgVO> listLazyByParent(Map<String, Object> map) {
		map.putIfAbsent("parentId_eq", CallcenterConstants.TOP_CODE_LONG);
		return coreOrgDao.listLazy(map);
    }

	@Override
	public List<OrgVO> pageTop(Map<String, Object> map) {
		map.put("parentId_eq", CallcenterConstants.TOP_CODE_LONG);
		return coreOrgDao.listLazy(map);
	}

    @Override
    public Long create(CoreOrg coreOrg) {
        CallcenterAssert.notTrue(coreOrgDao.existsByField(CoreOrg::getCode,coreOrg.getCode()), CallcenterError.Business, CODE_EXIST);

        if (Fc.isNull(coreOrg.getParentId()) || Fc.equalsValue(coreOrg.getParentId(), CallcenterConstants.TOP_CODE_LONG)){
            coreOrg.setParentId(Fc.toLong(CallcenterConstants.TOP_CODE));
            coreOrg.setAncestorId(CallcenterConstants.TOP_CODE);
        } else {
            coreOrg.setAncestorId(Fc.toStr(coreOrg.getParentId()).concat(StringPool.COMMA).concat(Fc.toStr(coreOrgDao.getById(coreOrg.getParentId()).getAncestorId())));
        }
		CacheUtil.clear(CacheNames.ORG_KEY);
        coreOrgDao.save(coreOrg);
		return coreOrg.getId();
    }

    @Override
    public long countByParentids(List<Long> ids) {
        return coreOrgDao.countInField(CoreOrg::getParentId, ids);
    }

    @Override
    public Boolean update(CoreOrg coreOrg) {
        CoreOrg org = coreOrgDao.getById(coreOrg.getId());

        if (StringUtils.isNotBlank(coreOrg.getCode())){
            CoreOrg tbCoreOrg = coreOrgDao.getOneByField(CoreOrg::getCode, coreOrg.getCode());
            if (tbCoreOrg != null && !NumberUtil.equals(tbCoreOrg.getId(),coreOrg.getId())){
                CallcenterAssert.createException(CallcenterError.Business, CODE_EXIST);
            }
        }

        if (Fc.notNull(coreOrg.getParentId())){
            coreOrg.setAncestorId(StringUtil.replace(org.getAncestorId(),Fc.toStr(org.getParentId()),Fc.toStr(coreOrg.getParentId())));
        }

		CacheUtil.clear(CacheNames.ORG_KEY);
        return coreOrgDao.updateById(coreOrg);
    }

    @Override
    public List<Tree<Long>> tree(Map<String, Object> map) {
        return coreOrgDao.tree(map);
    }

    @Override
    public List<Tree<Long>> tree(Long parentId, Map<String, Object> map) {
        return coreOrgDao.tree(parentId, map);
    }

    @Override
    public List<Long> queryChildIdById(Long id) {
        return coreOrgDao.queryChildIdById(id);
    }

}
