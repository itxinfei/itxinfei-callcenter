package com.itxinfei.callcenter.system.service.client.impl;

import cn.hutool.core.util.NumberUtil;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import com.itxinfei.callcenter.common.constants.CacheNames;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.redis.cache.CacheUtil;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.util.RandomUtil;
import com.itxinfei.callcenter.system.dbs.dao.client.CoreClientDao;
import com.itxinfei.callcenter.system.dbs.dao.client.mapper.CoreClientMapper;
import com.itxinfei.callcenter.system.dbs.entity.client.CoreClient;
import com.itxinfei.callcenter.system.service.client.CoreClientService;
import com.itxinfei.callcenter.system.vo.CoreClientVO;
import com.itxinfei.callcenter.system.vo.SelectIdNameVO;
import com.itxinfei.callcenter.system.vo.SelectVO;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.itxinfei.callcenter.common.constants.ServiceCodeConstants.CODE_EXIST;
import static com.itxinfei.callcenter.common.constants.ServiceCodeConstants.NOT_FOUND_DATA;
import static com.itxinfei.callcenter.common.constants.ServiceCodeConstants.REFRESH_TOKEN_LESS_ACCESS_TOKEN;

/**
 * 客户端服务实现
 * 
 * @author itxinfei（心飞为你飞）
 */
@Service
@AllArgsConstructor
@Slf4j
public class CoreClientServiceImpl extends BaseServiceImpl<CoreClientMapper, CoreClient> implements CoreClientService {

    private CoreClientDao coreClientDao;

    @Override
    public Optional<Long> queryIdByCode(String clientCode) {
        return coreClientDao.queryIdByCode(clientCode);
    }

	@Override
	public Long createOrUpdate(CoreClient coreClient) {
		if (Fc.isNull(coreClient.getId())){
			CallcenterAssert.notTrue(coreClient.getRefreshTokenValidity() <= coreClient.getAccessTokenValidity(), CallcenterError.Arg,REFRESH_TOKEN_LESS_ACCESS_TOKEN);
			CallcenterAssert.notTrue(coreClientDao.existsByField(CoreClient::getClientCode,coreClient.getClientCode()), CallcenterError.Business, CODE_EXIST);
		}else {
			CoreClient client =coreClientDao.getById(coreClient.getId());
			CallcenterAssert.notNull(client, CallcenterError.NotFind, NOT_FOUND_DATA);

			long refreshTokenValidity = Fc.isNull(coreClient.getRefreshTokenValidity())?client.getRefreshTokenValidity():coreClient.getRefreshTokenValidity();
			long accessTokenValidity = Fc.isNull(coreClient.getAccessTokenValidity())?client.getAccessTokenValidity():coreClient.getAccessTokenValidity();
			CallcenterAssert.notTrue(refreshTokenValidity <= accessTokenValidity,CallcenterError.Arg,REFRESH_TOKEN_LESS_ACCESS_TOKEN);

			Optional<Long> idOpt  = queryIdByCode(coreClient.getClientCode());
			idOpt.ifPresent(id -> CallcenterAssert.isTrue(NumberUtil.equals(id,client.getId()), CallcenterError.Business, CODE_EXIST));
		}

		CacheUtil.clear(CacheNames.CLIENT_KEY);
		coreClientDao.saveOrUpdate(coreClient);
		return coreClient.getId();
	}

	@Override
	public Pg<CoreClient> page(Map<String, Object> map) {
		return coreClientDao.pg(Wrappers.getQueryWrapper(map).orderBy(CoreClient::getSortNum).asc());
	}

	@Override
	public Pg<CoreClientVO> pageVO(Map<String, Object> map) {
		Pg<CoreClient> pg = page(map);
		return Pg.of(pg.getTotal(), pg.getList().stream().map(this::toVO).toList());
	}

	private CoreClientVO toVO(CoreClient row) {
		CoreClientVO vo = new CoreClientVO();
		BeanUtils.copyProperties(row, vo);
		return vo;
	}

	@Override
	public List<SelectIdNameVO> select() {
		return coreClientDao.select();
	}

	@Override
	public List<SelectVO> selectCode() {
		return coreClientDao.selectCode();
	}

	@Override
    public boolean saveOrUpdate(CoreClient coreClient){
        if (Fc.isNull(coreClient.getId())){
            coreClient.setClientSecret(RandomUtil.randomString(6));
        }
        return coreClientDao.saveOrUpdate(coreClient);
    }

    @Override
    public boolean save(CoreClient coreClient){
        coreClient.setClientSecret(RandomUtil.randomString(6));
        return coreClientDao.save(coreClient);
    }
}
