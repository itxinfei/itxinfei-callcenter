package com.itxinfei.callcenter.common.constants;

/**
 * 缓存名称
 *
 * @author itxinfei（心飞为你飞）
 **/
public interface CacheNames {

    /**
     * 用户缓存
     **/
    String USER_KEY = "itxinfei-callcenter:user";
    /** 通过手机号查询用户 **/
    String USER_PHPNE_KEY = "phone:";
    /** 通过账号查询用户 **/
    String USER_LOGINID_KEY = "loginId:";
    /** 获取用户的所有角色ID **/
    String USER_ROLEID_KEY = "roleId:";
    /** 通过第三方CODE获取用户 **/
    String USER_OTHERCODE_KEY = "otherCode:";
    /** 通过ID获取用户信息 **/
    String USER_DETAIL_KEY = "detail:";


    /**
     * 鉴权缓存
     **/
    String AUTH_KEY = "itxinfei-callcenter:auth:";
    /** 登陆验证码缓存KEY **/
    String CAPTCHA_KEY = AUTH_KEY+"captcha:";
    /** 手机号验证码缓存KEY **/
    String PHONE_KEY = AUTH_KEY+"phone:";
    /** 登陆用户权限缓存KEY **/
    String TOKEN_URL_KEY = AUTH_KEY+"token:";
    /** 登录用户数据权限缓存KEY **/
    String TOKEN_DATA_SCOPE_KEY = AUTH_KEY+"dataScope:";
    /** 登录用户在线信息 */
    String TOKEN_USER_KEY = AUTH_KEY+"user:";
    /** 刷新令牌服务端登记：按用户维度存最新 refreshToken，退出/改密即删，防止旧令牌无限续期 */
    String TOKEN_REFRESH_KEY = AUTH_KEY+"refresh:";



    /**
     * 系统参数缓存
     **/
    String PARAM_KEY = "itxinfei-callcenter:param";
    /** 系统参数key（code） **/
    String PARAM_CODE_KEY = "code:";

    /**
     * 字典缓存
     **/
    String DICT_KEY = "itxinfei-callcenter:dict";
    /** 通过字典类型查询字典列表 **/
    String DICT_TYPE_KEY = "type:";

    /**
     * 行政区域缓存
     **/
    String CITY_KEY = "itxinfei-callcenter:city";

    /** 通过CODE获取地区 **/
    String CITY_CODE_KEY = "code:";

    /**
     * 数据权限缓存
     **/
    String DATASCOPE_KEY = "itxinfei-callcenter:dataScope";
    /** 查询可所有角色执行得数据权限 **/
    String DATASCOPE_ALLROLE_KEY = "allRole:";
    /** 根据角色ID获取数据权限 **/
    String DATASCOPE_CLIENT_ROLE_KEY = "dataScope:client:role:";

    /**
     * 功能菜单缓存
     **/
    String FUNCTION_KEY = "itxinfei-callcenter:function";
    /** 通过角色ID查询接口URL **/
    String URL_CLIENT_ROLE_KEY = "url:client:role:";
    /* 通过角色ID查询所有菜单 **/
    String MENU_CLIENT_ROLE_KEY = "menu:client:role:";
    /** 通过角色ID查询功能码（按钮级权限，如 cdr:phone:plain） **/
    String CODE_CLIENT_ROLE_KEY = "code:client:role:";

    /**
     * 组织架构缓存
     **/
    String ORG_KEY = "itxinfei-callcenter:org";

    /** 通过ID获取部门 **/
    String ORG_DETAIL_KEY = "detail:";
    /** 根据部门ID获取下级所有ID key **/
    String ORG_CHILDID_KEY = "childId:";

    /**
     * 文件缓存
     **/
    String FILE_KEY = "itxinfei-callcenter:file";
    /** 文件详情 **/
    String FILE_BASE_KEY = "detail:";

    /**
     * 租户缓存
     **/
    String TENANT_KEY = "itxinfei-callcenter:tenant";
    /* 通过CODE获取租户信息 **/
    String TENANT_CODE_KEY = "code:";
    /** 通过CODE获取租户设置（config JSON，如录音告知音开关） **/
    String TENANT_CONFIG_KEY = "config:";

    /**
     * 客户端缓存
     **/
    String CLIENT_KEY = "itxinfei-callcenter:client";
    /** 通过CODE获取客户端信息 **/
    String CLIENTCODE_KEY = "code:";

    /**
     * 角色缓存
     **/
    String ROLE_KEY = "itxinfei-callcenter:role";
    /** 通过角色ID获取角色名称 **/
    String ROLENAME_KEY = "name:";
    /** 行政树形区域 **/
    String CITY_PARENT_REDIS_KEY = "city:list:pcodeTree";
    /** 行政列表区域 **/
    String CITY_PARENT_LIST_REDIS_KEY = "city:list:select";
    /** 行政Code区域 **/
    String CITY_PARENT_CODE_REDIS_KEY = "city:list:parentCode";

    /**
     * 岗位缓存
     **/
    String POST_KEY = "itxinfei-callcenter:post";
    /** 通过ID获取岗位 **/
    String POST_DETAIL_KEY = "detail:";


    /** 录音文件ID缓存 **/
    String RECORD_ID_KEY = "smart:record";
    /** 已落存储的录音标记缓存：recordId -> fileId，用于录音上传幂等判重 **/
    String RECORD_UPLOADED_KEY = "smart:record:uploaded";
}