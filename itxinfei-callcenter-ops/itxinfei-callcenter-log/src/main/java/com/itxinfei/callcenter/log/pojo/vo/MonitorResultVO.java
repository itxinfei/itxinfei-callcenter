package com.itxinfei.callcenter.log.pojo.vo;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 接口监控结果出参（DEC-17：控制器不得裸返实体）。
 *
 * <p>字段与导出用的 {@code LogMonitorResult} 对齐（去掉基类内部字段），
 * 列表页与导出各自取用，不再让实体直接出参。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class MonitorResultVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "服务名称")
    private String name;
    @Schema(description = "监控地址")
    private String path;
    @Schema(description = "接口地址")
    private String url;
    @Schema(description = "请求方式")
    private String method;
    @Schema(description = "请求异常")
    private String error;
    @Schema(description = "响应数据")
    private String respose;
    @Schema(description = "响应编码")
    private Integer resposeCode;
    @Schema(description = "接口返回数据")
    private String restfulResponse;
    @Schema(description = "header参数")
    private String header;
    @Schema(description = "body参数")
    private String body;
    @Schema(description = "是否成功")
    private Boolean isSuccess;
    @Schema(description = "响应时长 单位毫秒")
    private Long responseTime;
    @Schema(description = "创建时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime createTime;
}
