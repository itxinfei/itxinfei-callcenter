package com.itxinfei.callcenter.system.service.client;

import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.system.dbs.entity.client.CoreClient;
import com.itxinfei.callcenter.system.vo.CoreClientVO;
import com.itxinfei.callcenter.system.vo.SelectIdNameVO;
import com.itxinfei.callcenter.system.vo.SelectVO;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 客户端服务接口
 * 
 * @author itxinfei（心飞为你飞）
 */
public interface CoreClientService extends BaseService<CoreClient> {
    /**
     * 通过CODE查询客户端ID
     *
     * @author itxinfei（心飞为你飞）
     * @param clientCode 客户端编码
     * @return id
     **/
	Optional<Long> queryIdByCode(String clientCode);

	/**
	 * 创建或者更新
	 *
	 * @param coreClient 客户端信息
	 * @return  id
	 */
	Long createOrUpdate(CoreClient coreClient);

	/**
	 * 分页查询
	 *
	 * @param map 参数
	 * @return 分页结果
	 */
	Pg<CoreClient> page(Map<String, Object> map);

	/**
	 * 分页查询（DEC-17 出参）
	 *
	 * @author itxinfei（心飞为你飞）
	 * @param map 参数
	 * @return Pg&lt;CoreClientVO&gt; 分页结果
	 */
	Pg<CoreClientVO> pageVO(Map<String, Object> map);

	/**
	 * 查询下拉列表
	 *
	 * @author itxinfei（心飞为你飞）
	 * @return  数据
	 **/
	List<SelectIdNameVO> select();

	/**
	 * 查询下拉列表
	 *
	 * @author itxinfei（心飞为你飞）
	 * @return  数据
	 **/
	List<SelectVO> selectCode();
}
