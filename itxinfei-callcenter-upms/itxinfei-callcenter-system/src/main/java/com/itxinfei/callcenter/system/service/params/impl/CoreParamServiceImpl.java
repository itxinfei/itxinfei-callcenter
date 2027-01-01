package com.itxinfei.callcenter.system.service.params.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.redis.cache.CacheUtil;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.system.dbs.dao.params.CoreParamsDao;
import com.itxinfei.callcenter.system.dbs.dao.params.mapper.CoreParamsMapper;
import com.itxinfei.callcenter.system.dbs.entity.params.CoreParam;
import com.itxinfei.callcenter.system.service.params.CoreParamService;
import com.itxinfei.callcenter.system.vo.CoreParamVO;

import java.util.List;
import java.util.Map;

import static com.itxinfei.callcenter.common.constants.CacheNames.PARAM_KEY;
import static com.itxinfei.callcenter.common.constants.ServiceCodeConstants.CODE_EXIST;

/**
 * 参数服务实现
 * 
 * @author itxinfei（心飞为你飞）
 */
@Service
@RequiredArgsConstructor
public class CoreParamServiceImpl extends BaseServiceImpl<CoreParamsMapper, CoreParam> implements CoreParamService {

	private final CoreParamsDao coreParamsDao;

    @Override
    public String selectByCode(String code) {
        return coreParamsDao.selectValueByCode(code);
    }

	public boolean removeByIds(List<Long> ids) {
		CacheUtil.clear(PARAM_KEY);
		return coreParamsDao.removeByIds(ids);
	}

	/**
	 * 更新参数
	 *
	 * @param coreParam 参数
	 * @return 是否成功
	 */
	@Override
	public boolean updateById(CoreParam coreParam) {
		CacheUtil.clear(PARAM_KEY);
		return coreParamsDao.updateById(coreParam);
	}

	/**
	 * 保存参数
	 *
	 * @param coreParam 参数
	 * @return 是否成功
	 */
	@Override
	public Long create(CoreParam coreParam) {
		CallcenterAssert.notTrue(coreParamsDao.existsByField(CoreParam::getCode, coreParam.getCode()), CallcenterError.Business, CODE_EXIST);
		CacheUtil.clear(PARAM_KEY);
		coreParamsDao.save(coreParam);
		return coreParam.getId();
	}

	@Override
	public Pg<CoreParam> pageByMap(Map<String, Object> map) {
		return coreParamsDao.pg(Wrappers.getQueryWrapper(map).orderBy(CoreParam::getCreateTime).desc());
	}

	@Override
	public Pg<CoreParamVO> pageByMapVO(Map<String, Object> map) {
		Pg<CoreParam> pg = pageByMap(map);
		return Pg.of(pg.getTotal(), pg.getList().stream().map(this::toVO).toList());
	}

	private CoreParamVO toVO(CoreParam row) {
		CoreParamVO vo = new CoreParamVO();
		BeanUtils.copyProperties(row, vo);
		return vo;
	}

}
