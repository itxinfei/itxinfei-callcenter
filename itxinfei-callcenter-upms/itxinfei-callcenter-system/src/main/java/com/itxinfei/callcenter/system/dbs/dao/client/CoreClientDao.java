package com.itxinfei.callcenter.system.dbs.dao.client;

import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.system.dbs.dao.client.mapper.CoreClientMapper;
import com.itxinfei.callcenter.system.dbs.entity.client.CoreClient;
import com.itxinfei.callcenter.system.vo.SelectIdNameVO;
import com.itxinfei.callcenter.system.vo.SelectVO;

import java.util.List;
import java.util.Optional;

import static com.itxinfei.callcenter.system.dbs.entity.client.table.CoreClientTableDef.CORE_CLIENT;

/**
 * 客户端数据访问对象
 * 
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CoreClientDao extends CallcenterCrudService<CoreClientMapper, CoreClient> {

    /**
     * 通过CODE查询客户端ID
     *
     * @author itxinfei（心飞为你飞）
     * @param code 客户端编码
     * @return id
     **/
	public Optional<Long> queryIdByCode(String code){
		return super.getObjAsOpt(Wrappers.getQueryWrapper().select(CoreClient::getId).eq(CoreClient::getClientCode, code), Long.TYPE);
	}

	/**
	 * 查询下拉列表
	 *
	 * @author itxinfei（心飞为你飞）
	 * @return  数据
	 **/
	public List<SelectIdNameVO> select() {
		return super.listAs(Wrappers.getQueryWrapper()
				.select(CORE_CLIENT.ID.as(SelectIdNameVO::getId), CORE_CLIENT.NAME)
				.orderBy(CoreClient::getSortNum).asc(), SelectIdNameVO.class);
	}

	/**
	 * 查询下拉列表
	 *
	 * @author itxinfei（心飞为你飞）
	 * @return  数据
	 **/
	public List<SelectVO> selectCode() {
		return super.listAs(Wrappers.getQueryWrapper()
				.select(CORE_CLIENT.CLIENT_CODE.as(SelectVO::getCode), CORE_CLIENT.NAME)
				.orderBy(CoreClient::getSortNum).asc(), SelectVO.class);
	}
}
