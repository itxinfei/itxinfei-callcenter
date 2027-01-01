package com.itxinfei.callcenter.user.controller;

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
import com.itxinfei.callcenter.common.validated.group.Validation;
import com.itxinfei.callcenter.platform.auth.annotation.Function;
import com.itxinfei.callcenter.platform.auth.annotation.Menu;
import com.itxinfei.callcenter.platform.argument.RequestSingleBody;
import com.itxinfei.callcenter.platform.controller.BaseController;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.user.dbs.entity.CorePost;
import com.itxinfei.callcenter.user.service.CorePostService;
import com.itxinfei.callcenter.user.pojo.PostSelectVO;
import com.itxinfei.callcenter.user.pojo.PostDetailVO;
import com.itxinfei.callcenter.user.pojo.PostVO;

import java.util.List;
import java.util.Map;

/**
 * 岗位Controller
 *
 * @author itxinfei（心飞为你飞）
 * @date 2022-09-16 18:12
 */
@Tag(name = "岗位管理")
@RestController
@RequestMapping("/core/post")
@RequiredArgsConstructor
@Validated
public class PostController extends BaseController {

    private final CorePostService postService;

    @Function(value = "岗位列表",menus = {
        @Menu(client = "admin",menuCode = "POST",code = "POST_PAGE",type = Menu.TYPE.INTERFACE)
    })
    @Operation(summary = "分页")
    @Parameters({
        @Parameter(name = "pageNum", description = "第几页", example = "1", schema = @Schema(defaultValue = "1", type = "integer"), in = ParameterIn.QUERY, required = true),
        @Parameter(name = "pageSize", description = "每页长度", example = "10", schema = @Schema(defaultValue = "10", type = "integer"), in = ParameterIn.QUERY, required = true),
        @Parameter(name = "name", description = "岗位名称", in = ParameterIn.QUERY),
        @Parameter(name = "code", description = "岗位编码", in = ParameterIn.QUERY),
        @Parameter(name = "type_eq", description = "岗位类型 字典：POST_TYPE", in = ParameterIn.QUERY),
        @Parameter(name = "status_eq", description = "是否启用 字典：YN01", in = ParameterIn.QUERY)
    })
    @GetMapping(value = "/list", produces = "application/json")
    public R<Pg<PostVO>> list(@Ignore @RequestParam(required = false) Map<String,Object> map) {
        return R.data(postService.pageVo(map));
    }

	@Function(value = "新增岗位",menus = {
			@Menu(client = "admin",menuCode = "POST",code = "POST_ADD",type = Menu.TYPE.BTN)
	})
	@Operation(summary = "新增")
	@PostMapping(value = "/add", produces = "application/json")
	public R<Long> add(@RequestBody @Validated(Validation.Create.class) CorePost corePost) {
		if (Fc.isNull(corePost.getSort())){
			corePost.setSort(0);
		}
		if (Fc.isNull(corePost.getStatus())){
			corePost.setStatus(Boolean.TRUE);
		}

		return R.data(postService.createPost(corePost));
	}

	@Function(value = "编辑岗位",menus = {
			@Menu(client = "admin",menuCode = "POST",code = "POST_UPDATE",type = Menu.TYPE.BTN)
	})
	@Operation(summary = "编辑")
	@PutMapping(value = "/update", produces = "application/json")
	public R<Long> update(@NotNull(message = "岗位信息不能为空") @Validated(Validation.Update.class) @RequestBody CorePost corePost) {
		return R.data(postService.editById(corePost));
	}

	@Function(value = "删除岗位",menus = {
			@Menu(client = "admin",menuCode = "POST",code = "POST_DELETE",type = Menu.TYPE.BTN)
	})
	@Operation(summary = "删除")
	@DeleteMapping(value = "/delete", produces = "application/json")
	public R<Boolean> delete(@Parameter(description = "主键，多个逗号分割") @NotBlank(message = "主键不可为空") @RequestParam String ids) {
		return R.status(postService.deleteInIds(Fc.toLongList(ids)));
	}

	@Function(value = "启用停用",menus = {
			@Menu(client = "admin",menuCode = "POST",code = "POST_ENABLE",type = Menu.TYPE.BTN)
	})
	@Operation(summary = "启用停用")
	@PostMapping(value = "/enable/{id}", produces = "application/json")
	public R<Boolean> enable(@Parameter(description = "主键") @NotNull(message = "主键不可为空") @PathVariable("id") Long id,
							 @Parameter(description = "状态") @NotNull(message = "状态不可为空") @RequestSingleBody("status") Boolean status) {
		return R.status(postService.enable(id, status));
	}

	@Function(value = "岗位下拉",menus = {
			@Menu(client = "admin",menuCode = "SYSTEM_USER",code = "POST_SELECT",type = Menu.TYPE.INTERFACE)
	})
	@Operation(summary = "下拉列表")
	@GetMapping(value = "/select", produces = "application/json")
	public R<List<PostSelectVO>> select(@Parameter(description = "岗位名称") @RequestParam(required = false) String name) {
		return R.data(postService.listSelect(name));
	}














    @Function(value = "岗位详情",menus = {
        @Menu(client = "admin",menuCode = "POST",code = "POST_DETAIL",type = Menu.TYPE.BTN)
    })
    @Operation(summary = "详情")
    @GetMapping(value = "/get/{id}", produces = "application/json")
	public R<PostDetailVO> get(@Parameter(description = "主键") @NotNull(message = "主键不可为空") @PathVariable("id") Long id) {
        return R.data(toDetailVO(postService.getById(id)));
    }

	/** DEC-17：控制器只出 VO，实体不下沉到出参；取不到（跨租户 / 已删）时保持 200 + data=null 原语义 */
	private PostDetailVO toDetailVO(CorePost post) {
		if (post == null) {
			return null;
		}
		PostDetailVO vo = new PostDetailVO();
		BeanUtils.copyProperties(post, vo);
		return vo;
	}

}
