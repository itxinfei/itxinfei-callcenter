package com.itxinfei.callcenter.resource.service;


import com.itxinfei.callcenter.resource.dbs.entity.ResourceFile;
import com.itxinfei.callcenter.resource.dbs.entity.ResourceFileGroupDO;
import com.itxinfei.callcenter.resource.pojo.MoveBO;
import com.itxinfei.callcenter.resource.pojo.vo.ResourceFileGroupVO;
import com.itxinfei.callcenter.resource.pojo.vo.ResourceFileVO;
import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.platform.rsp.Pg;

import java.util.List;
import java.util.Map;

/**
 * 文件服务接口
 * <p>
 * 提供文件管理的相关服务方法
 * </p>
 *
 * @author itxinfei（心飞为你飞）
 */
public interface ResourceFileService extends BaseService<ResourceFile> {

    /**
     * 新增一个文件
     *
     * @author itxinfei（心飞为你飞）
     * @param file 文件实体
     * @return Boolean 是否新增成功
     */
    Boolean add(ResourceFile file);

    ResourceFile getById(Long id);

	Pg<ResourceFile> listPage(Map<String, Object> map);

	/**
	 * 分页查询文件（DEC-17 出参）
	 *
	 * @author itxinfei（心飞为你飞）
	 * @param map 查询条件
	 * @return Pg&lt;ResourceFileVO&gt; 分页结果
	 */
	Pg<ResourceFileVO> listPageVO(Map<String, Object> map);

	/**
	 * 根据ID获取文件内容
	 *
	 * @author itxinfei（心飞为你飞）
	 * @param id 文件ID
	 * @return byte[] 文件内容
	 */
	byte[] getContentById(Long id);

	ResourceFile detailFile(String id);

	@Override
	boolean updateById(ResourceFile file);

	/**
	 * 移动文件
	 *
	 * @author itxinfei（心飞为你飞）
	 * @param moveBO 移动参数
	 * @return Boolean 是否移动成功
	 */
	boolean move(MoveBO moveBO);

	/**
	 * 新增文件分组
	 *
	 * @author itxinfei（心飞为你飞）
	 * @param group 文件分组实体
	 * @return Boolean 是否新增成功
	 */
	Boolean addGroup(ResourceFileGroupDO group);

	/**
	 * 删除文件分组
	 *
	 * @author itxinfei（心飞为你飞）
	 * @param id 文件分组ID
	 * @return Boolean 是否删除成功
	 */
	Boolean deleteGroup(Long id);

	/**
	 * 修改文件分组
	 *
	 * @author itxinfei（心飞为你飞）
	 * @param group 文件分组实体
	 * @return Boolean 是否修改成功
	 */
	boolean updateGroup(ResourceFileGroupDO group);

	/**
	 * 分页查询文件分组
	 *
	 * @author itxinfei（心飞为你飞）
	 * @param map 查询条件
	 * @return Pg<ResourceFileGroupDO> 分页结果
	 */
	List<ResourceFileGroupDO> listGroup(Map<String, Object> map);

	/**
	 * 文件分组列表（DEC-17 出参）
	 *
	 * @author itxinfei（心飞为你飞）
	 * @param map 查询条件
	 * @return List&lt;ResourceFileGroupVO&gt; 分组列表
	 */
	List<ResourceFileGroupVO> listGroupVO(Map<String, Object> map);

}
