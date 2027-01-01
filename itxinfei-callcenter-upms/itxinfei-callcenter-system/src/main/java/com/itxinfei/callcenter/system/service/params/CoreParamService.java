package com.itxinfei.callcenter.system.service.params;

import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.system.dbs.entity.params.CoreParam;
import com.itxinfei.callcenter.system.vo.CoreParamVO;

import java.util.List;
import java.util.Map;

/**
 * 参数服务接口
 * 
 * @author itxinfei（心飞为你飞）
 */
public interface CoreParamService extends BaseService<CoreParam> {

    /**
     * 通过code查询参数值
     * 
     * @author itxinfei（心飞为你飞）
     * @param code 参数编码
     * @return 参数值
     */
    String selectByCode(String code);

	/**
     * 批量删除参数
     *
     * @param ids 参数ID
     * @return 是否成功
     */
	boolean removeByIds(List<Long> ids);

	/**
     * 更新参数
     *
     * @param coreParam 参数
     * @return 是否成功
     */
	boolean updateById(CoreParam coreParam);

	/**
     * 保存参数
     *
     * @param coreParam 参数
     * @return 是否成功
     */
	Long create(CoreParam coreParam);

	/**
	 * 分页查询
	 *
	 * @param map 查询条件
	 * @return  数据
	 */
    Pg<CoreParam> pageByMap(Map<String, Object> map);

    /**
     * 分页查询（DEC-17 出参）
     *
     * @author itxinfei（心飞为你飞）
     * @param map 参数
     * @return Pg&lt;CoreParamVO&gt; 分页结果
     */
    Pg<CoreParamVO> pageByMapVO(Map<String, Object> map);
}
