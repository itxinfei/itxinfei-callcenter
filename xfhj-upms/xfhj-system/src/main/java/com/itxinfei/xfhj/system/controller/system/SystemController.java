package com.itxinfei.xfhj.system.controller.system;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.itxinfei.xfhj.common.constants.ParamsConstants;
import com.itxinfei.xfhj.platform.controller.BaseController;
import com.itxinfei.xfhj.platform.dbs.config.properties.DemoProperties;
import com.itxinfei.xfhj.platform.dbs.tenant.JpowerTenantProperties;
import com.itxinfei.xfhj.platform.constants.JpowerConstants;
import com.itxinfei.xfhj.platform.rsp.R;
import com.itxinfei.xfhj.platform.util.ChainMap;
import com.itxinfei.xfhj.system.api.cache.param.ParamCache;

import java.util.Map;

import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;
import static com.itxinfei.xfhj.platform.auth.utils.constant.RoleConstant.ANONYMOUS_ID;
import static com.itxinfei.xfhj.platform.auth.utils.constant.RoleConstant.ROOT_ID;

/**
 * 系统设置控制器
 * 
 * @author mr.g
 */
@Tag(name = "系统设置")
@RestController
@RequestMapping("/core/system")
@RequiredArgsConstructor
public class SystemController extends BaseController {

    private final JpowerTenantProperties tenantProperties;
    private final DemoProperties demoProperties;

    @Operation(summary = "前端配置")
    @GetMapping(value = "/configure" , produces = APPLICATION_JSON_VALUE)
    public R<Map<String,Object>> configure(){
        return R.data(ChainMap.<String,Object>create()
				.put("anonymousRoleId", ANONYMOUS_ID)
				.put("rootRoleId", ROOT_ID)
				.put("menuCodeHeader", JpowerConstants.HEADER_MENU)
				.put("tenantCodeHeader", JpowerConstants.HEADER_TENANT)
                .put("languageCodeHeader", JpowerConstants.I18N_KEY)
                .put("enableDemo", demoProperties.isEnable())
                .put("enableTenant", tenantProperties.getEnable())
                .put("enableRegister", ParamCache.getBoolean(ParamsConstants.IS_REGISTER,Boolean.FALSE))
                .put("enableForgetPassword", ParamCache.getBoolean(ParamsConstants.IS_FORGET_PASSWORD,Boolean.FALSE))
				.build());
    }

}
