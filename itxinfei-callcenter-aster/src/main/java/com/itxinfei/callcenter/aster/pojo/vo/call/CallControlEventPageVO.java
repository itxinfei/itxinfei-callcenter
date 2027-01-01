package com.itxinfei.callcenter.aster.pojo.vo.call;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 呼叫控制事件增量结果。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "呼叫控制事件增量结果")
public class CallControlEventPageVO {

    @Schema(description = "本页最后一条事件序号，下次请求作为 afterId")
    private Long lastId = 0L;

    @Schema(description = "事件列表")
    private List<CallControlEventVO> events = new ArrayList<>();
}
