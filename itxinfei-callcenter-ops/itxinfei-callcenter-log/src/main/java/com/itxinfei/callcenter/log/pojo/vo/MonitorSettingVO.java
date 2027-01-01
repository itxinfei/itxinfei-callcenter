package com.itxinfei.callcenter.log.pojo.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 接口监控设置出参（DEC-17：控制器不得裸返实体）。
 *
 * <p>字段与前端 {@code apis/monitorSetting.ts} 的 MonitorSetup 契约一致，
 * 不带时间戳等库内字段。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class MonitorSettingVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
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
