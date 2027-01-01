package com.itxinfei.callcenter.log.dbs.entity;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import com.itxinfei.callcenter.platform.dbs.entity.BaseEntity;
import com.itxinfei.callcenter.platform.dbs.dictbind.annotation.Dict;

/**
 * 监控参数
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table("tb_log_monitor_param")
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = true)
public class LogMonitorParam extends BaseEntity {

    /** 主键，flexId 生成（历史表 id 列无默认值） */
    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    private Long id;

    @Schema(description = "服务名称",hidden = true)
    private String server;
    @Schema(description = "监控地址",hidden = true)
    private String path;
    @Schema(description = "请求方式",hidden = true)
    private String method;

    @Schema(description = "参数类型 字典:PARAM_TYPE")
    @Dict(name = "PARAM_TYPE")
    private String type;
    @Schema(description = "参数名称")
    private String name;
    @Schema(description = "参数值")
    private String value;

}
