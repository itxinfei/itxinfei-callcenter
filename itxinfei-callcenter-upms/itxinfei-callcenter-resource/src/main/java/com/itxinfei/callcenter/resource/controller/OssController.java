package com.itxinfei.callcenter.resource.controller;

import cn.hutool.core.util.IdUtil;
import com.github.xiaoymin.knife4j.annotations.Ignore;
import com.itxinfei.callcenter.common.validated.group.Validation;
import com.itxinfei.callcenter.resource.dbs.entity.ResourceOss;
import com.itxinfei.callcenter.resource.pojo.vo.ResourceOssVO;
import com.itxinfei.callcenter.resource.service.ResourceOssService;
import com.itxinfei.callcenter.resource.service.file.FileOperateBuilder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import com.itxinfei.callcenter.platform.auth.annotation.Function;
import com.itxinfei.callcenter.platform.auth.annotation.Menu;
import com.itxinfei.callcenter.platform.controller.BaseController;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.List;
import java.util.Map;

import static com.itxinfei.callcenter.common.constants.ServiceCodeConstants.NOT_FOUND_OSS;
import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;

/**
 * OSS配置管理
 * 
 * @author itxinfei（心飞为你飞）
 */
@Tag(name = "对象存储")
@Validated
@RestController
@RequestMapping("/oss")
@RequiredArgsConstructor
public class OssController extends BaseController {

    private final ResourceOssService ossService;
    private final FileOperateBuilder operateBuilder;

    @Function(value = "列表",menus = {
        @Menu(client = "admin",menuCode = "OSS",code = "OSS_LIST", type = Menu.TYPE.INTERFACE)
    })
    @Operation(summary = "分页查询")
    @Parameters({
		@Parameter(name = "pageNum", description = "第几页", example = "1", schema = @Schema(defaultValue = "1", type = "integer"), in = ParameterIn.QUERY, required = true),
		@Parameter(name = "pageSize", description = "每页长度", example = "10", schema = @Schema(defaultValue = "10", type = "integer"), in = ParameterIn.QUERY, required = true)
    })
    @GetMapping(value = "list", produces = APPLICATION_JSON_VALUE)
    public R<Pg<ResourceOssVO>> list(@Ignore @RequestParam(required = false) Map<String, Object> map){
        return R.data(ossService.pgVO(Wrappers.getQueryWrapper(map)));
    }

    @Function(value = "新增",menus = {
        @Menu(client = "admin",menuCode = "OSS",code = "OSS_ADD", type = Menu.TYPE.BTN)
    })
    @Operation(summary = "新增")
    @PostMapping(value = "add", produces = APPLICATION_JSON_VALUE)
    public R<Long> add(@Validated(Validation.Create.class) @RequestBody ResourceOss resourceOss){
        resourceOss.setCode(IdUtil.nanoId(6));
		ossService.save(resourceOss);
        return R.data(resourceOss.getId());
    }

    @Function(value = "默认",menus = {
            @Menu(client = "admin",menuCode = "OSS",code = "OSS_DEFAULT", type = Menu.TYPE.BTN)
    })
    @Operation(summary = "默认")
    @PostMapping(value = "default/{id}", produces = APPLICATION_JSON_VALUE)
    public R<Void> setDefault(@PathVariable("id") Long id){
        return R.status(ossService.setDefault(id));
    }

    @Function(value = "更新",menus = {
        @Menu(client = "admin",menuCode = "OSS",code = "OSS_UPDATE", type = Menu.TYPE.BTN)
    })
    @Operation(summary = "更新")
    @PutMapping(value = "update", produces = APPLICATION_JSON_VALUE)
    public R<Boolean> update(@Validated({Validation.Update.class}) @RequestBody ResourceOss resourceOss){
        ResourceOss oss = ossService.getById(resourceOss.getId());
        CallcenterAssert.notNull(oss, CallcenterError.NotFind, NOT_FOUND_OSS);
		
		// code 无法修改
        resourceOss.setCode(oss.getCode());
        operateBuilder.removeBuilder(oss.getCode());
        return R.status(ossService.updateById(resourceOss));
    }

    @Function(value = "删除",menus = {
        @Menu(client = "admin",menuCode = "OSS",code = "OSS_DELETE", type = Menu.TYPE.BTN)
    })
    @Operation(summary = "删除")
    @DeleteMapping(value = "delete/{ids}", produces = APPLICATION_JSON_VALUE)
    public R<Boolean> delete(@Parameter(description = "主键，多个用逗号分隔") @NotBlank(message = "主键不可为空") @PathVariable("ids") String ids){
        List<ResourceOss> list = ossService.listByIds(Fc.toLongList(ids));
        list.forEach(oss-> operateBuilder.removeBuilder(oss.getCode()));
        return R.status(ossService.removeByIds(Fc.toLongList(ids)));
    }

}
