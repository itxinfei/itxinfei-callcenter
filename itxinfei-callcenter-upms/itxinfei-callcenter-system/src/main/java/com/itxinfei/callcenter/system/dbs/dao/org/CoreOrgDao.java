package com.itxinfei.callcenter.system.dbs.dao.org;


import cn.hutool.core.lang.tree.Tree;
import com.mybatisflex.core.query.QueryMethods;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.util.MapUtil;
import com.itxinfei.callcenter.system.dbs.dao.org.mapper.CoreOrgMapper;
import com.itxinfei.callcenter.system.dbs.entity.org.CoreOrg;
import com.itxinfei.callcenter.system.vo.OrgVO;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static com.itxinfei.callcenter.system.dbs.entity.org.table.CoreOrgTableDef.CORE_ORG;

/**
 * 组织机构数据访问对象
 * 
 * @author itxinfei（心飞为你飞）
 */
@Repository
@RequiredArgsConstructor
public class CoreOrgDao extends CallcenterCrudService<CoreOrgMapper, CoreOrg> {

	/**
	 * 获取列表
	 * <p>
	 * 方案：使用应用层处理 hasChildren 字段，避免 MyBatis-Flex 嵌套子查询的参数绑定问题
	 * </p>
	 *
	 * @param map
	 * @return
	 */
	public List<OrgVO> listLazy(Map<String, Object> map) {
		// 先查询主数据（不包含 hasChildren）
		List<OrgVO> result = super.listAs(Wrappers.getQueryWrapper(map)
				.select(CORE_ORG.DEFAULT_COLUMNS)
				.from(CORE_ORG).as("t")
				.orderBy(CORE_ORG.SORT.asc()), OrgVO.class);

		// 获取查询结果的 ID 列表
		List<Long> orgIds = result.stream()
				.map(OrgVO::getId)
				.collect(Collectors.toList());

		// 批量查询哪些 ID 有子节点
		if (Fc.isNotEmpty(orgIds)) {
			List<Long> hasChildrenIds = super.objListAs(
					Wrappers.getQueryWrapper(MapUtil.removeIf(map, entry -> entry.getKey().startsWith("parentId")))
							.select(QueryMethods.distinct(CORE_ORG.PARENT_ID))
							.from(CORE_ORG)
							.where(CORE_ORG.PARENT_ID.in(orgIds)),
					Long.class);

			// 设置 hasChildren 字段
			result.forEach(org ->
				org.setHasChildren(hasChildrenIds.contains(org.getId()))
			);
		}

		return result;
	}

	public List<Tree<Long>> tree(Map<String, Object> map) {
		return super.tree(Wrappers.getTreeWrapper(CoreOrg::getId, CoreOrg::getParentId)
				.map(map)
				.select(CoreOrg::getName)
				.orderBy(CoreOrg::getSort).asc());
	}

	public List<Tree<Long>> tree(Long parentId, Map<String, Object> map) {
		return super.tree(Wrappers.getTreeWrapper(CoreOrg::getId, CoreOrg::getParentId)
				.lazy(parentId)
				.map(map)
				.select(CoreOrg::getName)
				.orderBy(CoreOrg::getSort).asc());
	}

	public List<Long> queryChildIdById(Long id) {
		return super.objListAs(Wrappers.getQueryWrapper()
				.select(CoreOrg::getId)
				.like(CoreOrg::getAncestorId,id), Long.class);
	}
}
