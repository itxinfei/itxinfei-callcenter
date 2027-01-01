package com.itxinfei.callcenter.system.controller.system;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.itxinfei.callcenter.common.constants.ParamsConstants;
import com.itxinfei.callcenter.platform.controller.BaseController;
import com.itxinfei.callcenter.platform.dbs.config.properties.DemoProperties;
import com.itxinfei.callcenter.platform.dbs.tenant.CallcenterTenantProperties;
import com.itxinfei.callcenter.platform.constants.CallcenterConstants;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.platform.util.ChainMap;
import com.itxinfei.callcenter.system.api.cache.param.ParamCache;

import java.util.Map;

import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;
import static com.itxinfei.callcenter.platform.auth.utils.constant.RoleConstant.ANONYMOUS_ID;
import static com.itxinfei.callcenter.platform.auth.utils.constant.RoleConstant.ROOT_ID;

/**
 * 系统设置控制器
 * 
 * @author itxinfei（心飞为你飞）
 */
@Tag(name = "系统设置")
@RestController
@RequestMapping("/core/system")
@RequiredArgsConstructor
public class SystemController extends BaseController {

    private final CallcenterTenantProperties tenantProperties;
    private final DemoProperties demoProperties;

    @Operation(summary = "前端配置")
    @GetMapping(value = "/configure" , produces = APPLICATION_JSON_VALUE)
    public R<Map<String,Object>> configure(){
        return R.data(ChainMap.<String,Object>create()
				.put("anonymousRoleId", ANONYMOUS_ID)
				.put("rootRoleId", ROOT_ID)
				.put("menuCodeHeader", CallcenterConstants.HEADER_MENU)
				.put("tenantCodeHeader", CallcenterConstants.HEADER_TENANT)
                .put("languageCodeHeader", CallcenterConstants.I18N_KEY)
                .put("enableDemo", demoProperties.isEnable())
                .put("enableTenant", tenantProperties.getEnable())
                .put("enableRegister", ParamCache.getBoolean(ParamsConstants.IS_REGISTER,Boolean.FALSE))
                .put("enableForgetPassword", ParamCache.getBoolean(ParamsConstants.IS_FORGET_PASSWORD,Boolean.FALSE))
				.build());
    }

}
