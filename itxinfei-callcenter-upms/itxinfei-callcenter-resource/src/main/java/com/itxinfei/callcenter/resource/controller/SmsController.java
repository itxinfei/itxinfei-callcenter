package com.itxinfei.callcenter.resource.controller;

import com.github.xiaoymin.knife4j.annotations.Ignore;
import com.itxinfei.callcenter.common.validated.group.Validation;
import com.itxinfei.callcenter.resource.dbs.entity.ResourceSms;
import com.itxinfei.callcenter.resource.pojo.SmsSelectVO;
import com.itxinfei.callcenter.resource.pojo.SmsSendVO;
import com.itxinfei.callcenter.resource.pojo.vo.ResourceSmsVO;
import com.itxinfei.callcenter.resource.service.ResourceSmsService;
import com.itxinfei.callcenter.resource.service.sms.SmsBuilder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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

import static com.itxinfei.callcenter.common.constants.ServiceCodeConstants.CODE_EXIST;
import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;

/**
 * 短信配置控制器
 * <p>
 * 短信配置表前端控制器
 * </p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Tag(name = "短信配置")
@Validated
@RestController
@RequestMapping("/sms")
@RequiredArgsConstructor
public class SmsController extends BaseController {

    private final ResourceSmsService resourceSmsService;
    private final SmsBuilder smsBuilder;

    @Function(value = "列表",menus = {
        @Menu(client = "admin",menuCode = "SMS",code = "SMS_LIST", type = Menu.TYPE.INTERFACE)
    })
    @Operation(summary = "分页查询")
	@Parameters({
        @Parameter(name = "pageNum", description = "第几页", example = "1", schema = @Schema(defaultValue = "1", type = "integer"), in = ParameterIn.QUERY, required = true),
        @Parameter(name = "pageSize", description = "每页长度", example = "10", schema = @Schema(defaultValue = "10", type = "integer"), in = ParameterIn.QUERY, required = true)
	})
    @GetMapping(value = "list", produces = APPLICATION_JSON_VALUE)
    public R<Pg<ResourceSmsVO>> list(@Ignore @RequestParam(required = false) Map<String, Object> map){
        return R.data(resourceSmsService.pgVO(Wrappers.getQueryWrapper(map)));
    }

    @Function(value = "编辑",menus = {
        @Menu(client = "admin", menuCode = "SMS", code = "SMS_UPDATE", type = Menu.TYPE.BTN)
    })
    @Operation(summary = "更新")
    @PutMapping(value = "/update", produces = APPLICATION_JSON_VALUE)
    public R<Boolean> update(@Validated(Validation.Update.class) @RequestBody ResourceSms resourceSms){
        if (Fc.isNotBlank(resourceSms.getCode())){
            ResourceSms sms = resourceSmsService.getByCode(resourceSms.getCode());
            if (Fc.notNull(sms)){
                CallcenterAssert.isTrue(Fc.equalsValue(sms.getId(), resourceSms.getId()), CallcenterError.Business, CODE_EXIST);
            }
        }

        return R.status(resourceSmsService.updateById(resourceSms));
    }

    @Function(value = "删除",menus = {
        @Menu(client = "admin", menuCode = "SMS", code = "SMS_DEL", type = Menu.TYPE.BTN)
    })
    @Operation(summary = "删除")
    @DeleteMapping(value = "/delete", produces = APPLICATION_JSON_VALUE)
    public R<Boolean> delete(@Parameter(description = "主键，多个逗号分隔", required = true) @NotBlank(message = "主键不可为空") @RequestParam String ids){
        return R.status(resourceSmsService.removeByIds(Fc.toLongList(ids)));
    }

    @Function(value = "新增",menus = {
        @Menu(client = "admin",menuCode = "SMS",code = "SMS_ADD", type = Menu.TYPE.BTN)
    })
    @Operation(summary = "新增")
    @PostMapping(value = "/add", produces = APPLICATION_JSON_VALUE)
    public R<Long> add(@Validated(Validation.Create.class) @RequestBody ResourceSms resourceSms){
        ResourceSms sms = resourceSmsService.getByCode(resourceSms.getCode());
        CallcenterAssert.notTrue(Fc.notNull(sms), CallcenterError.Business, CODE_EXIST);
		resourceSmsService.save(resourceSms);
        return R.data(resourceSms.getId());
    }

    @Function(value = "调试",menus = {
        @Menu(client = "admin",menuCode = "SMS",code = "SMS_TEST", type = Menu.TYPE.BTN)
    })
    @Operation(summary = "调试")
    @PostMapping(value = "/test", produces = APPLICATION_JSON_VALUE)
    public R<Boolean> test(@NotNull(message = "请求体不可为空") @Valid @RequestBody SmsSendVO smsSendVO){
        smsBuilder.getTemplate(smsSendVO.getCodeName()).sendSingleThrow(smsSendVO.getTemplateParams(), smsSendVO.getPhone());
        return R.ok();
    }

    @Function(value = "短信下拉",menus = {
        @Menu(client = "admin",menuCode = "CALL_ROUTER",btnCode = "CALL_ROUTER_CONFIG",code = "CALL_ROUTER_SMS_SELECT", type = Menu.TYPE.INTERFACE),
        @Menu(client = "admin", menuCode = "CALL_AGENT", btnCode = "CALL_AGENT_SKILL_LIST", code = "CALL_AGENT_SKILL_SMS", type = Menu.TYPE.INTERFACE),
        @Menu(client = "admin", menuCode = "CALL_AGENT", btnCode = "CALL_AGENT_SKILL_TOOL", code = "CALL_AGENT_TOOL_SMS", type = Menu.TYPE.INTERFACE)
    })
    @Operation(summary = "短信下拉")
    @GetMapping(value = "/select", produces = APPLICATION_JSON_VALUE)
    public R<List<SmsSelectVO>> select(){
        return R.data(resourceSmsService.listAs(Wrappers.getQueryWrapper()
                .select(ResourceSms::getCode, ResourceSms::getName, ResourceSms::getParameters), SmsSelectVO.class));
    }

}
