package com.itxinfei.callcenter.user.pojo;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.itxinfei.callcenter.platform.dbs.dictbind.annotation.Dict;
import com.itxinfei.callcenter.platform.util.support.excel.Excel;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Date;

/**
 * 用户列表 / 详情出参（DEC-17：控制器不得裸返实体，VO 也不得继承实体）。
 *
 * <p>原实现为 {@code UserVO extends CoreUser}，基类内部字段
 * （tenantCode / createOrg / createUser / updateUser / deleteTime / params）会随响应整包外泄。
 * 本类改为纯 POJO：只保留页面与导出用得到的业务字段，密码列（{@code password}）不再声明。</p>
 *
 * <p>白名单口径：{@code createTime} 页面确有展示，按 DEC-17 第十批白名单保留；
 * {@code updateTime} / {@code createUser} 无消费方，不再输出。</p>
 *
 * <p>非列字段（{@code roleIds} / {@code orgName} / {@code postName} / {@code roleName} /
 * {@code onLine}）由 DAO 聚合查询或服务层回填，不参与 mybatisflex 列映射。</p>
 *
 * <p>注意：内部 Feign 接口 {@code /feign/core/user/get} 需要 {@code tenantCode}，
 * 已改为直接从实体取数（见 {@code UserClientController#get}），不要再用本 VO 兜。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class UserVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    private Long id;

    @Schema(description = "登录用户名")
    @Excel(name = "登录用户名")
    private String loginId;

    @Schema(description = "头像")
    private String avatar;

    @Schema(description = "昵称")
    @Excel(name = "昵称")
    private String nickName;

    @Schema(description = "用户姓名")
    @Excel(name = "用户姓名")
    private String userName;

    @Schema(description = "性别 字典SEX")
    @Excel(name = "性别", readConverterExp = "MAN=男,FEMALE=女", combo = {"男", "女"})
    @Dict(name = "SEX")
    private String sex;

    @Schema(description = "证件类型 字典ID_TYPE")
    @Excel(name = "证件类型", readConverterExp = "1=身份证,2=中国护照,3=台胞证,4=外国护照,5=外国人永居证", combo = {"身份证", "中国护照", "台胞证", "外国护照", "外国人永居证"})
    @Dict(name = "ID_TYPE")
    private Integer idType;

    @Schema(description = "证件号码")
    @Excel(name = "证件号码")
    private String idNo;

    @Schema(description = "用户类型 字典USER_TYPE")
    @Excel(name = "用户类型", readConverterExp = "0=系统用户,1=普通用户,2=单位用户,3=会员,9=匿名用户", combo = {"系统用户,", "普通用户", "单位用户", "会员"})
    @Dict(name = "USER_TYPE")
    private Integer userType;

    @Schema(description = "出生日期")
    @Excel(name = "出生日期")
    @JSONField(format = "yyyy-MM-dd")
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATE_PATTERN, locale = "zh_CN")
    private Date birthday;

    @Schema(description = "邮箱")
    @Excel(name = "邮箱")
    private String email;

    @Schema(description = "电话")
    @Excel(name = "电话")
    private String telephone;

    @Schema(description = "地址")
    @Excel(name = "地址")
    private String address;

    @Schema(description = "邮编")
    @Excel(name = "邮编")
    private String postCode;

    @Schema(description = "第三方平台标识")
    private String otherCode;

    @Schema(description = "最后登录日期")
    @Excel(name = "最后登录日期", dateFormat = "yyyy-MM-dd HH:mm:ss", type = Excel.Type.EXPORT)
    @JSONField(format = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private Date lastLoginTime;

    @Schema(description = "登录次数")
    @Excel(name = "登录次数", type = Excel.Type.EXPORT)
    private Integer loginCount;

    @Schema(description = "是否激活")
    @Excel(name = "是否激活", readConverterExp = "true=是,false=否", combo = {"是,", "否"})
    private Boolean activationStatus;

    @Schema(description = "激活码")
    private String activationCode;

    @Schema(description = "部门主键")
    @Excel(name = "部门ID", type = Excel.Type.IMPORT)
    private Long orgId;

    @Schema(description = "岗位ID")
    private Long postId;

    @Schema(description = "角色ID，多个逗号分割")
    private String roleIds;

    @Schema(description = "部门名称")
    @Excel(name = "部门名称", type = Excel.Type.EXPORT)
    private String orgName;

    @Schema(description = "岗位名称")
    @Excel(name = "岗位名称", type = Excel.Type.EXPORT)
    private String postName;

    @Schema(description = "角色名称")
    @Excel(name = "角色名称", type = Excel.Type.EXPORT)
    private String roleName;

    @Schema(description = "在线数量")
    private Integer onLine;

    @Schema(description = "创建时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime createTime;

}
