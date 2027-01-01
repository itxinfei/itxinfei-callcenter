package com.itxinfei.callcenter.system.service.dict;


import cn.hutool.core.lang.tree.Tree;
import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.system.api.dto.SelectDTO;
import com.itxinfei.callcenter.system.dbs.entity.dict.CoreDict;
import com.itxinfei.callcenter.system.vo.DictVO;

import java.util.List;
import java.util.Map;

/**
 * 字典服务接口
 * 
 * @author itxinfei（心飞为你飞）
 */
public interface CoreDictService extends BaseService<CoreDict> {

    /**
     * 保存或者修改字典
     * 
     * @author itxinfei（心飞为你飞）
     * @param dict 字典实体
     * @return 是否保存成功
     */
    Long saveDict(CoreDict dict);

    /**
     * 查询字典列表
     * 
     * @author itxinfei（心飞为你飞）
     * @param map 查询条件
     * @return 字典视图列表
     */
	List<DictVO> listByType(Map<String, Object> map);

	/**
	 * 查询字典列表
	 *
	 * @author itxinfei（心飞为你飞）
	 * @param map 查询条件
	 * @return 字典视图分页列表
	 */
	Pg<DictVO> pageByType(Map<String, Object> map);

    /**
     * 通过字典类型查询字典列表
     * 
     * @author itxinfei（心飞为你飞）
     * @param dictTypeCode 字典类型编码
     * @return 字典列表
     */
    List<SelectDTO> listByTypeCode(String dictTypeCode);

	/**
	 * 停用字典
	 *
	 * @author itxinfei（心飞为你飞）
	 * @param id 字典id
	 * @return 是否停用成功
	 */
	boolean stopDict(Long id, Boolean status);

	/**
	 * 批量删除字典
	 *
	 * @author itxinfei（心飞为你飞）
	 * @param ids 字典id列表
	 * @return 是否删除成功
	 */
	boolean removeByIds(List<Long> ids);

	List<Tree<Long>> tree(String dictTypeCode);

	/**
	 * 字典选择框
	 *
	 * @author itxinfei（心飞为你飞）
	 * @param dictTypeCode 字典类型编码
	 * @return 字典选择框
	 */
	List<Tree<Long>> dictSelect(String dictTypeCode);
}
