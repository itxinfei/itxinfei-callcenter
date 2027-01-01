package com.itxinfei.callcenter.platform.swagger.property;

import cn.hutool.core.collection.ListUtil;
import com.itxinfei.callcenter.platform.constants.CallcenterConstants;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.security.SecurityScheme;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;
import java.util.Map;

import static com.itxinfei.callcenter.platform.constants.CallcenterConstants.ITXINFEI_CALLCENTER;

/**
 * swagger配置参数
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@ConfigurationProperties(prefix = "itxinfei-callcenter.swagger")
public class SwaggerProperties {

    /** 客户端识别码请求头名，与 SecureConstant.BASIC_HEADER_KEY / AuthController 注释保持同一口径 */
    public static final String CLIENT = CallcenterConstants.CLIENT_HEADER;
    public static final String ITXINFEI_CALLCENTER_AUTH = CallcenterConstants.AUTH_HEADER;
    public static final String MENU_CODE = CallcenterConstants.HEADER_MENU;

    /**
     * 接口文档名称
     **/
    private String title = "心飞接口文档系统";
    /**
     * 接口文档描述
     **/
    private String description = "心飞接口文档系统";
    /**
     * 文档下方的license显示信息
     **/
    private String license = "Powered By 心飞";
    /**
     * license点击跳转链接
     **/
    private String licenseUrl = "https://gitee.com/itxinfei/itxinfei-callcenter";
    /**
     * 服务条款
     **/
    private String termsOfServiceUrl = "http:localhost";
    /**
     * 服务版本
     **/
    private String version = CallcenterConstants.ITXINFEI_CALLCENTER_VERSION;
    /**
     * 摘要
     **/
    private String summary;
    /**
     * 联系人信息
     **/
    private Contact contact = new Contact().name("心飞").url("localhost").email("");
    /**
     * 鉴权信息
     **/
    private List<SecurityScheme> authorization = ListUtil.of
            (new SecurityScheme()
                            .name(ITXINFEI_CALLCENTER_AUTH)
                            .type(SecurityScheme.Type.HTTP)
                            .scheme(ITXINFEI_CALLCENTER)
                            .bearerFormat("JWT")
                            .description("请输入TOKEN"),
                    new SecurityScheme()
                            .name(CLIENT)
                            .type(SecurityScheme.Type.APIKEY)
                            .in(SecurityScheme.In.HEADER)
                            .description("请输入客户端识别码，形如：Basic base64(clientCode:clientSecret)"),
                    new SecurityScheme()
                            .name(MENU_CODE)
                            .type(SecurityScheme.Type.APIKEY)
                            .in(SecurityScheme.In.HEADER)
                            .description("请输入上级菜单用于数据权限"));

    /**
     * 接口分组
     **/
    private Map<String, GroupInfo> groups;

    @Data
    public static class GroupInfo {
        private List<String> pathsToMatch;
        private List<String> packagesToScan;
        private List<String> pathsToExclude;
        private List<String> packagesToExclude;
    }
}
