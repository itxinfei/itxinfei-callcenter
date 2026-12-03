package com.itxinfei.xfhj.aster.dbs.entity.realtime;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import com.itxinfei.xfhj.platform.dbs.entity.TenantEntity;

/**
 * 实时对话轮次留档。
 *
 * <p>AI 通话的逐条消息已落 {@code call_info_detail}，但那一层是"碎消息"：看不出第几轮、
 * 模型整段应答是什么、这轮有没有被客户打断。本表按轮次补上这三层信息，供事后追溯与质检回放使用。</p>
 *
 * <p>音频（模型应答 PCM）暂不落库：体量大且需要对象存储，先只保留文本与打断状态。</p>
 *
 * @author 心飞
 */
@Data
@Table(value = "call_realtime_turn")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class CallRealtimeTurnDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "主键")
    private Long id;

    @Schema(description = "智能体ID")
    private Long agentId;

    @Schema(description = "通话UniqueID，对应 call_info.linked_id")
    private String linkedId;

    @Schema(description = "Asterisk通道名，日志定位用")
    private String channelName;

    @Schema(description = "轮次序号，从1开始递增")
    private Integer seq;

    @Schema(description = "用户本句话")
    private String userText;

    @Schema(description = "模型本轮应答文本，被打断时为截断前已生成部分")
    private String botText;

    @Schema(description = "本轮是否被打断：true 打断（文本不完整）")
    private Boolean interrupted;
}
