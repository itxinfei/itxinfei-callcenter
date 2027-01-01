package com.itxinfei.callcenter.system.service.role.impl;

import cn.hutool.core.collection.ListUtil;
import cn.hutool.core.lang.tree.Tree;
import cn.hutool.core.util.NumberUtil;
import cn.hutool.core.util.StrUtil;
import com.itxinfei.callcenter.common.constants.AppConstant;
import com.itxinfei.callcenter.common.constants.CacheNames;
import com.itxinfei.callcenter.common.enums.FunctionTargetEnum;
import com.itxinfei.callcenter.common.enums.FunctionTypeEnum;
import com.itxinfei.callcenter.system.dbs.dao.client.CoreClientDao;
import com.itxinfei.callcenter.system.dbs.dao.role.CoreFunctionDao;
import com.itxinfei.callcenter.system.dbs.dao.role.CoreFunctionMenuDao;
import com.itxinfei.callcenter.system.dbs.dao.role.CoreRoleFunctionDao;
import com.itxinfei.callcenter.system.dbs.dao.role.mapper.CoreFunctionMapper;
import com.itxinfei.callcenter.system.dbs.entity.function.CoreFunction;
import com.itxinfei.callcenter.system.service.role.CoreFunctionService;
import com.itxinfei.callcenter.system.vo.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;
import com.itxinfei.callcenter.platform.auth.annotation.Menu;
import com.itxinfei.callcenter.platform.auth.config.FunctionGenerate;
import com.itxinfei.callcenter.platform.auth.utils.ShieldUtil;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.dbs.support.ForestNodeMerger;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.deploy.property.CallcenterProperties;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.exception.CallcenterException;
import com.itxinfei.callcenter.platform.nacos.utils.NacosUtil;
import com.itxinfei.callcenter.platform.redis.cache.CacheUtil;
import com.itxinfei.callcenter.platform.constants.StringPool;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.util.MapUtil;
import com.itxinfei.callcenter.platform.util.StringUtil;

import java.util.*;
import java.util.stream.Collectors;

import static com.itxinfei.callcenter.common.constants.ServiceCodeConstants.*;
import static com.itxinfei.callcenter.platform.auth.endpoint.BuiltEndpoint.PATH;
import static com.itxinfei.callcenter.platform.constants.CallcenterConstants.TOP_CODE;
import static com.itxinfei.callcenter.platform.constants.CallcenterConstants.TOP_CODE_LONG;

/**
 * 功能服务实现
 * 
 * @author itxinfei（心飞为你飞）
 */
@Service
@RequiredArgsConstructor
public class CoreFunctionServiceImpl extends BaseServiceImpl<CoreFunctionMapper, CoreFunction> implements CoreFunctionService {

    private final RestTemplate restTemplate;
    private final CoreFunctionDao coreFunctionDao;
    private final CoreRoleFunctionDao coreRoleFunctionDao;
    private final CoreFunctionMenuDao functionMenuDao;
    private final CoreClientDao clientDao;
    private final CallcenterProperties callcenterProperties;

    @Override
    public List<Tree<Long>> treeMenuTypeByClientId(List<Long> roleIds, Long clientId) {
		if (Fc.isEmpty(roleIds)) {
			return ListUtil.empty();
		}
        return coreFunctionDao.treeMenuTypeByClientId(roleIds, clientId);
    }

    @Override
    public List<FunctionVO> listFunction(Map<String,Object> map) {
        return coreFunctionDao.listFunction(map);
    }


    @Override
    public Long create(CoreFunction coreFunction) {
		coreFunction.setParentId(Fc.toLong(coreFunction.getParentId(), TOP_CODE_LONG));
		coreFunction.setIsHide(Fc.toBoolean(coreFunction.getIsHide(), Boolean.FALSE));

		CallcenterAssert.notTrue(coreFunctionDao.existsByField(CoreFunction::getCode, coreFunction.getCode()), CallcenterError.Business, CODE_EXIST);

        if (Fc.equalsValue(coreFunction.getParentId(), TOP_CODE_LONG)){
            coreFunction.setAncestorId(TOP_CODE);
        }else {
			String ancestorId = coreFunctionDao.selectAncestorIdById(coreFunction.getParentId());
            coreFunction.setAncestorId(Fc.toStr(coreFunction.getParentId()).concat(StringPool.COMMA).concat(Fc.toStr(ancestorId, "")));
        }

        coreFunctionDao.save(coreFunction);
		CacheUtil.clear(CacheNames.FUNCTION_KEY);
		return coreFunction.getId();
    }

    @Override
    public Boolean delete(List<Long> ids) {
		CallcenterAssert.notTrue(coreFunctionDao.existsInField(CoreFunction::getParentId, ids), CallcenterError.Business, DELETE_EXIST_CHILD);

		CacheUtil.clear(CacheNames.FUNCTION_KEY);
        coreRoleFunctionDao.removeRealByFunctionId(ids);
        functionMenuDao.removeRealByFunctionId(ids);
        return coreFunctionDao.removeRealByIds(ids);
    }

    @Override
    public Boolean update(CoreFunction coreFunction) {
		if (org.apache.commons.lang3.StringUtils.isNotBlank(coreFunction.getCode())){
			CoreFunction function = coreFunctionDao.getOneByField(CoreFunction::getCode, coreFunction.getCode());
			if (function != null && !NumberUtil.equals(function.getId(), coreFunction.getId())){
				CallcenterAssert.createException(CallcenterError.Business, CODE_EXIST);
			}
		}

        CoreFunction function = coreFunctionDao.getById(coreFunction.getId());
        if (Fc.notNull(function) && Fc.notEqualsValue(function.getParentId(),coreFunction.getParentId())){
			// 如果是最高级菜单切换到其他菜单下面，就删除和顶级菜单的关联关系
            if (Fc.notNull(coreFunction.getParentId()) && Fc.notEqualsValue(coreFunction.getParentId(), TOP_CODE_LONG) && Fc.equalsValue(function.getParentId(), TOP_CODE_LONG)){
                functionMenuDao.removeRealByFunctionId(Collections.singletonList(function.getId()));
            }
        }

        if (Fc.notNull(coreFunction.getParentId())){
			String ancestorId = coreFunctionDao.selectAncestorIdById(coreFunction.getParentId());
			coreFunction.setAncestorId(Fc.toStr(coreFunction.getParentId()).concat(StringPool.COMMA).concat(Fc.toStr(ancestorId, StrUtil.EMPTY)));
        }

		CacheUtil.clear(CacheNames.FUNCTION_KEY);
        return coreFunctionDao.updateById(coreFunction);
    }

    @Override
    public boolean saveHierarchy(Long parentId, List<Long> ids) {
        functionMenuDao.removeRealByFunctionId(ids);

        List<CoreFunction> list = coreFunctionDao.listDescendantsByIds(ids);
        CoreFunction parentFunction = coreFunctionDao.getById(parentId);
        List<Long> oldParents = list.stream().filter(f->ids.contains(f.getId())).map(CoreFunction::getParentId).collect(Collectors.toList());
        list.forEach(f->{
            if (ids.contains(f.getId())){
                f.setParentId(parentId);
				if (Fc.isNull(parentFunction)) {
					f.setAncestorId(Fc.toStr(parentId));
				} else {
					f.setAncestorId(parentFunction.getAncestorId().concat(StringPool.COMMA).concat(Fc.toStr(parentId)));
				}
            }else {
                f.setAncestorId(StringUtil.replaceFirst(f.getAncestorId(), Fc.toStrList(Fc.join(oldParents)), Fc.toStr(parentId)));
            }
        });
        return coreFunctionDao.updateBatch(list);
    }

    /**
     * 查询菜单列表
     * 
     * @author itxinfei（心飞为你飞）
     * @param map 查询条件
     * @return 数据功能列表
     */
    @Override
    public List<DataFunctionVO> listDataFunction(Map<String, Object> map) {
        Long menuId = Fc.toLong(map.remove("menuId_eq"));
        return coreFunctionDao.listDataFunction(menuId, map, ShieldUtil.isRoot() ? null : ShieldUtil.getUserRole());
    }

    /**
     * 客户端下的接口资源
     * 
     * @author itxinfei（心飞为你飞）
     * @param roleIds 角色ID列表
     * @param clientId 客户端ID
     * @return 接口资源列表
     */
    @Override
    public List<FunctionSimpleVO> listInterface(List<Long> roleIds, Long clientId) {
        return coreFunctionDao.listInterface(roleIds,clientId);
    }

	@Override
	public List<SelectIdNameVO> selectByClientId(Long clientId) {
		return coreFunctionDao.selectByClientId(clientId);
	}

	@Override
	public Long getIdByCode(String code) {
		return coreFunctionDao.getIdByCode(code);
	}

	/**
	 * 根据功能编码查询功能是否存在
	 *
	 * @param codeExistsBO 功能编码
	 * @return 功能ID
	 * @author itxinfei（心飞为你飞）
	 */
	@Override
	public boolean existsByCode(CodeExistsBO codeExistsBO) {
		return coreFunctionDao.existsByCode(codeExistsBO);
	}

	@Override
    public Set<Long> queryUrlIdByRole(List<Long> roleIds) {
        return new HashSet<>(coreRoleFunctionDao.listFunctionIdByRole(roleIds));
    }

    @Override
    public List<Tree<Long>> lazyTreeByRole(Long parentId, List<Long> roleIds) {
        return coreFunctionDao.lazyTreeByRoleIds(parentId, roleIds);
    }

    @Override
    public List<String> getUrlsByRoleIds(List<Long> roleIds, String clientCode) {
		Long clientId = clientDao.queryIdByCode(clientCode).orElseThrow(()->new CallcenterException(CallcenterError.NotFind.getCode(), NOT_FOUND_CLIENT));
        return coreFunctionDao.listUrlByRole(roleIds, clientId);
	}

	@Override
	public List<String> getCodesByRoleIds(List<Long> roleIds, String clientCode) {
		Long clientId = clientDao.queryIdByCode(clientCode).orElseThrow(()->new CallcenterException(CallcenterError.NotFind.getCode(), NOT_FOUND_CLIENT));
		return coreFunctionDao.listCodeByRole(roleIds, clientId);
	}

    @Override
    public List<Tree<Long>> listMenuByRoleId(List<Long> roleIds, String clientCode, Long topMenuId) {
        if (Fc.isEmpty(roleIds)){
            return ListUtil.empty();
        }

        List<Tree<Long>> list = coreFunctionDao.treeInfo(roleIds, null, clientDao.queryIdByCode(clientCode).orElseThrow(()->new CallcenterException(CallcenterError.NotFind.getCode(), NOT_FOUND_CLIENT)), null, FunctionTypeEnum.MENU);

        //获取顶部菜单关联的左侧菜单
        if (Fc.notNull(topMenuId) && Fc.isNotEmpty(list)){
            Set<Long> listId = new HashSet<>(functionMenuDao.listFunctionId(topMenuId));
            list = list.stream().filter(function -> listId.contains(function.getId())).toList();
        }
        return list;
    }

    @Override
    public List<Tree<Long>> menuTreeByRoleIds(List<Long> roleIds, Long clientId, Long topMenuId) {
        List<Tree<Long>> list = coreFunctionDao.treeMenu(roleIds, clientId);

        if (Fc.isNull(topMenuId)){
            return list;
        }

        List<Long> functionIds = functionMenuDao.listFunctionId(topMenuId);
        if (Fc.isEmpty(functionIds)){
            return ListUtil.empty();
        }
        return list.stream().filter(tree->functionIds.contains(tree.getId())).collect(Collectors.toList());
    }

    @Override
    public List<Tree<Long>> treeClientMenu(List<Long> roleIds) {
		List<SelectIdNameVO> clients = clientDao.select();
		List<Tree<Long>> list = coreFunctionDao.treeMenu(roleIds, null);


		List<Tree<Long>> tree = ForestNodeMerger.mergeTree(clients);

		tree.forEach(t->{
			t.setChildren(list.stream()
					.filter(f->Fc.equalsValue(t.getId(), f.get("clientId")))
					.peek(f->f.setParentId(t.getId())).toList());
			if (t.hasChild()) {
				t.put("disabled",Boolean.FALSE);
			} else {
				t.put("disabled",Boolean.FALSE);
			}
		});

		return tree;
    }

    @Override
    public List<String> listBtnByRoleId(List<Long> roleIds) {
        Long clientId = clientDao.queryIdByCode(ShieldUtil.getClientCode()).orElseThrow(() -> new CallcenterException(CallcenterError.NotFind.getCode(), NOT_FOUND_CLIENT));
        return coreFunctionDao.listCodeByRoleIdClientBtn(roleIds, clientId);
    }

    @Override
    public List<Tree<Long>> treeButByMenu(List<Long> roleIds, Long parentId, Long clientId) {
        List<Long> parentIds = coreFunctionDao.listIdByRoleIdParentId(roleIds, parentId, clientId);
        if (Fc.isEmpty(parentIds)){
            return ListUtil.empty();
        }
        return coreFunctionDao.treeInfo(roleIds, parentId, clientId, parentIds, FunctionTypeEnum.BTN);
    }

    @Override
    public List<Tree<Long>> listTreeByRoleId(List<Long> roleIds) {
		Long clientId = clientDao.queryIdByCode(ShieldUtil.getClientCode()).orElseThrow(() -> new CallcenterException(CallcenterError.NotFind.getCode(), NOT_FOUND_CLIENT));
        return coreFunctionDao.treeFunction(roleIds, clientId);
    }

    private List<Map> getFunctionList() {

        if (CallcenterProperties.Server.BOOT.equals(callcenterProperties.getServer())) {
            return ListUtil.of(FunctionGenerate.functions);
        }

        List<String> servers = NacosUtil.getAllServers();
        if (Fc.isNotEmpty(servers)){
            List<Map> list = servers.stream().map(name-> {
                try {
                    return restTemplate.getForObject("http://"+name+PATH, Map.class);
                }catch (Exception e){
                    return new HashMap();
                }
            }).toList();
            return list;
        }
        return ListUtil.empty();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean generateFunction() {
        List<Map> list = getFunctionList();

        //拿到所有的菜单
        List<CoreFunction> menus = coreFunctionDao.listMenu(FunctionTypeEnum.MENU);
        if (Fc.isEmpty(menus)) {
            CacheUtil.clear(CacheNames.FUNCTION_KEY);
            return true;
        }

        //拿到所有的code，只要不重复的code才去存储
        List<String> allCode = coreFunctionDao.objListAs(Wrappers.getQueryWrapper().select(CoreFunction::getCode), String.class);

        CollectedFunctions collected = collectFunctions(list, menus, allCode);
        saveFunctions(collected);

		CacheUtil.clear(CacheNames.FUNCTION_KEY);
        return true;
    }

    /**
     * 汇总各服务上报的功能点，返回待保存列表与「按钮级功能 -> 所属按钮 code」映射
     */
    private CollectedFunctions collectFunctions(List<Map> list, List<CoreFunction> menus, List<String> allCode) {
        Map<String, String> btnParentCodes = new HashMap<>();
        List<CoreFunction> functionList = new ArrayList<>();
        for (Map<?, ?> map : list) {
            if (Fc.isEmpty(map)) {
                continue;
            }
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                Optional<CoreFunction> menu = menus.stream()
                        .filter(f -> Fc.equalsValue(f.getCode(), entry.getKey()))
                        .findFirst();
                menu.ifPresent(tbCoreFunction -> appendFunctions(entry.getValue(), tbCoreFunction, allCode, functionList, btnParentCodes));
            }
        }
        return new CollectedFunctions(functionList, btnParentCodes);
    }

    /**
     * 逐个解析单个菜单下的功能点，去重规则与重构前一致：已在待存列表或库中存在的 code 不再入库
     */
    @SuppressWarnings("unchecked")
    private void appendFunctions(Object functions, CoreFunction menu, List<String> allCode,
                                 List<CoreFunction> functionList, Map<String, String> btnParentCodes) {
        for (Map<String, Object> fun : (List<Map<String, Object>>) functions) {
            String code = MapUtil.getStr(fun, "code");
            if (!functionList.stream().noneMatch(f -> Fc.equalsValue(f.getCode(), code)) || allCode.contains(code)) {
                continue;
            }
            CoreFunction function = buildFunction(fun, menu);
            if (!Fc.isEmpty(MapUtil.getStr(fun, "btnCode"))) {
                btnParentCodes.put(code, MapUtil.getStr(fun, "btnCode"));
            }
            functionList.add(function);
        }
    }

    private CoreFunction buildFunction(Map<String, Object> fun, CoreFunction menu) {
        CoreFunction function = new CoreFunction();
        function.setCode(MapUtil.getStr(fun, "code"));
        function.setFunctionName(MapUtil.getStr(fun, "name"));
        function.setAlias(MapUtil.getStr(fun, "alias"));
        // BOOT环境有项目名为前缀，需要去除
        function.setUrl(AppConstant.stripServicePrefix(MapUtil.getStr(fun, "url")));
        function.setClientId(menu.getClientId());
        if (Fc.isEmpty(fun.get("btnCode"))) {
            function.setParentId(menu.getId());
            function.setAncestorId(Fc.toStr(menu.getAncestorId(), TOP_CODE).concat(StringPool.COMMA).concat(Fc.toStr(menu.getId())));
        }
        function.setFunctionType(Objects.requireNonNull(FunctionTypeEnum.getEnumByType(MapUtil.get(fun, "type", Menu.TYPE.class)), "未找到枚举[FunctionTypeEnum]").getValue());
        function.setTarget(FunctionTargetEnum.SELF.getValue());
        function.setIsHide(Boolean.FALSE);
        return function;
    }

    private void saveFunctions(CollectedFunctions collected) {
        List<CoreFunction> functionList = collected.functionList();
        if (Fc.isEmpty(functionList)) {
            return;
        }

        //菜单级功能直接保存
        List<CoreFunction> menuLevel = functionList.stream().filter(f -> Fc.notNull(f.getParentId())).collect(Collectors.toList());
        if (Fc.isNotEmpty(menuLevel)) {
            coreFunctionDao.saveBatch(menuLevel);
        }

        //按钮级功能按 btnParentCodes 回填父级后再保存
        List<CoreFunction> buttonLevel = functionList.stream().filter(f -> Fc.isNull(f.getParentId())).collect(Collectors.toList());
        if (Fc.isEmpty(buttonLevel)) {
            return;
        }
        Map<String, CoreFunction> idCode = coreFunctionDao.selectIdByCode(new HashSet<>(collected.btnParentCodes().values()));
        coreFunctionDao.saveBatch(buttonLevel.stream().peek(f -> {
            CoreFunction parent = idCode.get(collected.btnParentCodes().get(f.getCode()));
            f.setParentId(parent.getId());
            f.setAncestorId(Fc.toStr(parent.getAncestorId(), TOP_CODE).concat(StringPool.COMMA).concat(Fc.toStr(parent.getId())));
        }).collect(Collectors.toList()));
    }

    private record CollectedFunctions(List<CoreFunction> functionList, Map<String, String> btnParentCodes) {
    }

}
