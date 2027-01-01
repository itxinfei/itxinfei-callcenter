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

/**
 * 监控设置
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "tb_log_monitor_setting")
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = true)
public class LogMonitorSetting extends BaseEntity {

    /**
     * 主键。
     * <br/>
     * 历史建表的 id 列没有自增默认值，必须由 flexId 生成器显式赋值，否则插入报
     * “Field 'id' doesn't have a default value”。
     */
    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    private Long id;

    @Schema(description = "服务名称")
    private String server;
    @Schema(description = "监控地址")
    private String path;
    @Schema(description = "所属分组")
    private String tag;
    @Schema(description = "请求方式")
    private String method;
    @Schema(description = "是否监控 字典YN01")
    private Integer isMonitor;
    @Schema(description = "respose正确status,多个逗号分割")
    private String code;
    @Schema(description = "js代码")
    private String execJs;

}
