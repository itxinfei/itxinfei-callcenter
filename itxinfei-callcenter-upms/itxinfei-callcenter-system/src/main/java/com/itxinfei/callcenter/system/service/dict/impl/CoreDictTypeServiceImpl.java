package com.itxinfei.callcenter.system.service.dict.impl;

import cn.hutool.core.lang.tree.Tree;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;
import com.itxinfei.callcenter.common.constants.CacheNames;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.exception.XfhjError;
import com.itxinfei.callcenter.platform.exception.XfhjAssert;
import com.itxinfei.callcenter.platform.redis.cache.CacheUtil;
import com.itxinfei.callcenter.platform.constants.XfhjConstants;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.system.dbs.dao.dict.CoreDictDao;
import com.itxinfei.callcenter.system.dbs.dao.dict.CoreDictTypeDao;
import com.itxinfei.callcenter.system.dbs.dao.dict.mapper.CoreDictTypeMapper;
import com.itxinfei.callcenter.system.dbs.entity.dict.CoreDictType;
import com.itxinfei.callcenter.system.service.dict.CoreDictTypeService;

import java.util.List;

import static com.itxinfei.callcenter.common.constants.ServiceCodeConstants.CODE_EXIST;
import static com.itxinfei.callcenter.common.constants.ServiceCodeConstants.DELETE_CHILD;
import static com.itxinfei.callcenter.common.constants.ServiceCodeConstants.NOT_FOUND_DICT_RYPE;

/**
 * 字典类型服务实现
 * 
 * @author mr.g
 */
@Service
@AllArgsConstructor
public class CoreDictTypeServiceImpl extends BaseServiceImpl<CoreDictTypeMapper, CoreDictType> implements CoreDictTypeService {

    private CoreDictTypeDao coreDictTypeDao;
    private CoreDictDao coreDictDao;

    @Override
    public List<Tree<Long>> tree() {
        return coreDictTypeDao.tree();
    }

    @Override
    public Boolean deleteDictType(List<Long> ids) {
        List<String> listCode = coreDictTypeDao.listCodeByIds(ids);
        if (listCode.size() > 0){
            XfhjAssert.notTrue(coreDictTypeDao.existsByQuery(ids), XfhjError.Business, DELETE_CHILD);
        }

        if (coreDictTypeDao.removeByIdsDel(ids)){
			coreDictDao.removeByTypeCode(listCode);
			CacheUtil.clear(CacheNames.DICT_KEY);
            return true;
        }else {
            return false;
        }
    }

    @Override
    public Boolean addDictType(CoreDictType dictType) {
        dictType.setParentId(Fc.isNull(dictType.getParentId()) ? Fc.toLong(XfhjConstants.TOP_CODE) : dictType.getParentId());

        XfhjAssert.notTrue(coreDictTypeDao.existsByField(CoreDictType::getDictTypeCode,dictType.getDictTypeCode()), XfhjError.Business, CODE_EXIST);
		CacheUtil.clear(CacheNames.DICT_KEY);
        return coreDictTypeDao.save(dictType);
    }

    @Override
    public Boolean updateDictType(CoreDictType dictType) {
        String code = coreDictTypeDao.getCodeById(dictType.getId());
		XfhjAssert.notEmpty(code, XfhjError.NotFind, NOT_FOUND_DICT_RYPE);

        if (coreDictTypeDao.updateById(dictType)){
            if (Fc.isNotBlank(dictType.getDictTypeCode())){
				coreDictDao.updateDictTypeCode(dictType.getDictTypeCode(), code);
            }
			CacheUtil.clear(CacheNames.DICT_KEY);
            return true;
        }
        return false;
    }

}
