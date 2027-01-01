package com.itxinfei.callcenter.system.controller.function;

import com.github.xiaoymin.knife4j.annotations.Ignore;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import com.itxinfei.callcenter.common.constants.CacheNames;
import com.itxinfei.callcenter.common.validated.group.Validation;
import com.itxinfei.callcenter.platform.auth.annotation.Function;
import com.itxinfei.callcenter.platform.auth.annotation.Menu;
import com.itxinfei.callcenter.platform.argument.RequestSingleBody;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.redis.cache.CacheUtil;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.util.RandomUtil;
import com.itxinfei.callcenter.system.dbs.entity.function.CoreDataScope;
import com.itxinfei.callcenter.system.service.role.CoreDataScopeService;
import com.itxinfei.callcenter.system.service.role.CoreFunctionService;
import com.itxinfei.callcenter.system.service.role.CoreRoleDataService;
import com.itxinfei.callcenter.system.vo.CoreDataScopeVO;
import com.itxinfei.callcenter.system.vo.DataFunctionVO;

import java.util.List;
import java.util.Map;

import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;
import static com.itxinfei.callcenter.common.constants.ServiceCodeConstants.NOT_FOUND_DATA;
import static com.itxinfei.callcenter.platform.constants.CallcenterConstants.TOP_CODE;
import static com.itxinfei.callcenter.platform.constants.CallcenterConstants.TOP_CODE_LONG;

/**
 * 数据权限入口
 * 
 * @author itxinfei（心飞为你飞）
 */
@Tag(name = "数据权限管理")
@Validated
@RestController
@RequestMapping("/core/dataScope")
@RequiredArgsConstructor
public class DataScopeController {

    private final CoreDataScopeService dataScopeService;
    private final CoreRoleDataService roleDataService;
    private final CoreFunctionService coreFunctionService;

    @Function(value = "数据权限ID",menus = {
            @Menu(client = "admin",menuCode = "SYSTEM_ROLE",btnCode = "SYSTEM_DATASCOPE_LIST",code = "SYSTEM_DATASCOPE_LISTID",type = Menu.TYPE.INTERFACE)
    })
    @Operation(summary = "通过角色ID查询所有数据权限ID")
    @GetMapping(value = "/listIdByRoleId", produces = APPLICATION_JSON_VALUE)
    public R<List<Long>> listIdByRoleId(@Parameter(description = "角色ID 多个逗号分割", required = true) @NotBlank(message = "角色ID不可为空") @RequestParam String roleIds){
        return R.data(roleDataService.listDataIdByRoleId(Fc.toLongList(roleIds)));
    }

    @Function(value = "数据权限",menus = {
            @Menu(client = "admin",menuCode = "SYSTEM_ROLE",code = "SYSTEM_DATASCOPE_LIST",type = Menu.TYPE.BTN)
    })
    @Operation(summary = "通过菜单ID查询列表")
    @GetMapping(value = "/listByMenuId/{menuId}", produces = APPLICATION_JSON_VALUE)
    public R<List<CoreDataScopeVO>> listByMenuId(@Parameter(description = "菜单ID",required = true) @PathVariable("menuId") Long menuId){
        return R.data(dataScopeService.listByMenuIdVO(menuId));
    }

    @Function(value = "数据赋权",menus = {
            @Menu(client = "admin",menuCode = "SYSTEM_ROLE",btnCode = "SYSTEM_DATASCOPE_LIST",code = "SYSTEM_DATASCOPE_ROLE",type = Menu.TYPE.BTN)
    })
    @Operation(summary = "角色赋权")
    @PostMapping(value = "/roleDataScope", produces = APPLICATION_JSON_VALUE)
    public R<Boolean> roleDataScope(@Parameter(description = "角色主键",required = true) @NotNull(message = "角色主键不可为空") @RequestSingleBody Long roleId,
                                    @Parameter(description = "数据权限主键,多个逗号分割") @RequestSingleBody(required = false) List<Long> dataIds){
        return R.status(dataScopeService.roleDataScope(roleId, dataIds));
    }

	@Function(value = "列表",menus = {
			@Menu(client = "admin",menuCode = "SYSTEM_DATASCOPE",code = "SYSTEM_DATASCOPE_LISTPAGE",type = Menu.TYPE.BTN)
	})
	@Operation(summary = "分页列表")
	@Parameters({
			@Parameter(name = "pageNum", description = "第几页", example = "1", schema = @Schema(defaultValue = "1", type = "integer"), in = ParameterIn.QUERY, required = true),
			@Parameter(name = "pageSize", description = "每页长度", example = "10", schema = @Schema(defaultValue = "10", type = "integer"), in = ParameterIn.QUERY, required = true),
			@Parameter(name = "scopeCode", description = "权限编号", in = ParameterIn.QUERY),
			@Parameter(name = "scopeName", description = "权限名称", in = ParameterIn.QUERY),
			@Parameter(name = "scopeType_eq", description = "权限类型 字典DATA_SCOPE_TYPE", in = ParameterIn.QUERY),
			@Parameter(name = "allRole_eq", description = "是否所有角色都执行", in = ParameterIn.QUERY)
	})
	@GetMapping(value = "/listPage/{menuId}", produces = APPLICATION_JSON_VALUE)
	public R<Pg<CoreDataScopeVO>> listPage(@Parameter(description = "菜单ID", required = true) @PathVariable("menuId") Long menuId,
										 @Ignore @RequestParam(required = false) Map<String,Object> map){
		map.put("menuId_eq", menuId);
		return R.data(dataScopeService.pgVO(map));
	}

	@Function(value = "新增",menus = {
			@Menu(client = "admin",menuCode = "SYSTEM_DATASCOPE", btnCode = "SYSTEM_DATASCOPE_LISTPAGE",code = "SYSTEM_DATASCOPE_ADD",type = Menu.TYPE.BTN)
	})
	@Operation(summary = "新增")
	@PostMapping(value = "/add", produces = APPLICATION_JSON_VALUE)
	public R<Long> add(@Validated(Validation.Create.class) @RequestBody CoreDataScope dataScope){
		return R.data(dataScopeService.create(dataScope));
	}

	@Function(value = "修改",menus = {
			@Menu(client = "admin",menuCode = "SYSTEM_DATASCOPE", btnCode = "SYSTEM_DATASCOPE_LISTPAGE",code = "SYSTEM_DATASCOPE_UPDATE",type = Menu.TYPE.BTN)
	})
	@Operation(summary = "修改")
	@PutMapping(value = "/update", produces = APPLICATION_JSON_VALUE)
	public R<Boolean> update(@Validated(Validation.Update.class) @RequestBody CoreDataScope dataScope){
		CacheUtil.clear(CacheNames.DATASCOPE_KEY);
		return R.status(dataScopeService.updateById(dataScope));
	}

	@Function(value = "删除",menus = {
			@Menu(client = "admin",menuCode = "SYSTEM_DATASCOPE", btnCode = "SYSTEM_DATASCOPE_LISTPAGE",code = "SYSTEM_DATASCOPE_DELETE",type = Menu.TYPE.BTN)
	})
	@Operation(summary = "删除")
	@DeleteMapping(value = "/delete/{id}", produces = APPLICATION_JSON_VALUE)
	public R<Boolean> delete(@Parameter(description = "主键",required = true) @PathVariable("id") Long id){
		CacheUtil.clear(CacheNames.DATASCOPE_KEY);
		return R.status(dataScopeService.removeRealById(id));
	}

	@Function(value = "复制",menus = {
			@Menu(client = "admin",menuCode = "SYSTEM_DATASCOPE", btnCode = "SYSTEM_DATASCOPE_LISTPAGE",code = "SYSTEM_DATASCOPE_COPY",type = Menu.TYPE.BTN)
	})
	@Operation(summary = "复制")
	@PostMapping(value = "/copy/{id}", produces = APPLICATION_JSON_VALUE)
	public R<Long> copy(@Parameter(description = "主建", required = true) @PathVariable("id") Long id){
		CoreDataScope dataScope = dataScopeService.getById(id);
		CallcenterAssert.notNull(dataScope, CallcenterError.NotFind, NOT_FOUND_DATA);

		dataScope.setId(null);
		dataScope.setScopeCode(RandomUtil.randomStringUpper(6));
		return R.data(dataScopeService.create(dataScope));
	}

	@Function(value = "数据权限菜单列表",menus = {
			@Menu(client = "admin",menuCode = "SYSTEM_DATASCOPE",code = "SYSTEM_DATASCOPE_MENU",type = Menu.TYPE.INTERFACE)
	})
	@Operation(summary = "数据权限菜单列表")
	@Parameters({
			@Parameter(name = "parentId_eq", description = "父级节点",example = TOP_CODE,required = true, in = ParameterIn.QUERY),
			@Parameter(name = "alias", description = "别名", in = ParameterIn.QUERY),
			@Parameter(name = "code", description = "编码", in = ParameterIn.QUERY),
			@Parameter(name = "functionType_eq", description = "是否菜单 字典YN01", in = ParameterIn.QUERY),
			@Parameter(name = "functionName", description = "功能名称", in = ParameterIn.QUERY),
			@Parameter(name = "url", description = "功能URL", in = ParameterIn.QUERY),
			@Parameter(name = "menuId_eq", description = "顶级菜单ID", in = ParameterIn.QUERY)
	})
	@GetMapping(value = "/listDataByParent/{clientId}", produces = APPLICATION_JSON_VALUE)
	public R<List<DataFunctionVO>> listDataByParent(@Parameter(description = "客户端ID") @PathVariable("clientId") Long clientId,
													@Ignore @RequestParam(required = false) Map<String,Object> map){
		map.putIfAbsent("parentId_eq", TOP_CODE_LONG);
		map.put("clientId_eq", clientId);
		return R.data(coreFunctionService.listDataFunction(map));
	}

















    @Function(value = "详情",menus = {
		@Menu(client = "admin",menuCode = "SYSTEM_DATASCOPE", btnCode = "SYSTEM_DATASCOPE_LISTPAGE",code = "SYSTEM_DATASCOPE_DETAIL",type = Menu.TYPE.BTN)
    })
    @Operation(summary = "详情")
    @GetMapping(value = "/queryById/{id}", produces = APPLICATION_JSON_VALUE)
    public R<CoreDataScopeVO> queryById(@Parameter(description = "主键",required = true) @PathVariable("id") Long id){
        return R.data(toVO(dataScopeService.getById(id)));
    }

	/** DEC-17：控制器只出 VO，实体不下沉到出参；取不到（跨租户 / 已删）时保持 200 + data=null 原语义 */
	private CoreDataScopeVO toVO(CoreDataScope dataScope) {
		if (dataScope == null) {
			return null;
		}
		CoreDataScopeVO vo = new CoreDataScopeVO();
		BeanUtils.copyProperties(dataScope, vo);
		return vo;
	}

}
