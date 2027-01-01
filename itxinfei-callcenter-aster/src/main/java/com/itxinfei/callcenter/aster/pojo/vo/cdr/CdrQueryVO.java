package com.itxinfei.callcenter.aster.pojo.vo.cdr;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 通话记录查询条件
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class CdrQueryVO {

    @Schema(description = "电话号码，模糊匹配")
    private String phone;

    @Schema(description = "呼叫类型 1:呼入 2:呼出 3:内部通话")
    private Integer type;

    @Schema(description = "呼出类型 10:机器人呼出 21:分机直拨呼出 22:网页拨号呼出")
    private Integer outType;

    @Schema(description = "最后处理坐席/分机")
    private String extension;

    @Schema(description = "中继线路，模糊匹配")
    private String channelLine;

    @Schema(description = "通话状态 0:开始 1:响铃 2:接听 3:保持 10:挂断 101:分机响铃 102:分机接听")
    private Integer state;

    @Schema(description = "挂断状态 1000:正常 1001:空号 1002:未接听 1017:忙 1018:未应答 1021:拒接 9998:坐席已满 9999:异常")
    private Integer hangupState;

    @Schema(description = "是否转人工")
    private Boolean isTransfer;

    @Schema(description = "话术重复：true 只看有重复的，false 只看没重复的，不传不过滤")
    private Boolean hasRepeat;

    @Schema(description = "通话链路ID，精确匹配")
    private String linkedId;

    @Schema(description = "开始时间，支持 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss")
    private String beginTime;

    @Schema(description = "结束时间，支持 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss")
    private String endTime;

    @Schema(description = "导出号码是否脱敏：默认 true；false 导出完整手机号，服务端记审计日志")
    private Boolean mask = Boolean.TRUE;
}
