package com.itxinfei.callcenter.aster.dbs.entity.tts;

import com.itxinfei.callcenter.platform.dbs.entity.TenantEntity;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * TTS 预生成批次：只记汇总计数与状态，明细见 {@link TtsPregenItemDO}。
 * <p>提交即落库返回任务ID，合成在线程池里跑，进程重启按 status 恢复。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "tts_pregen_task")
@EqualsAndHashCode(callSuper = true)
public class TtsPregenTaskDO extends TenantEntity {

    /**
     * 记录唯一ID。
     */
    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "记录唯一ID")
    private Long id;

    /**
     * 总条数。
     */
    @Schema(description = "总条数")
    private Integer totalCount;

    /**
     * 成功条数。
     */
    @Schema(description = "成功条数")
    private Integer successCount;

    /**
     * 失败条数。
     */
    @Schema(description = "失败条数")
    private Integer failedCount;

    /**
     * 状态：0-待处理，1-执行中，2-已完成（失败条目不改变任务终态，看 failedCount）。
     */
    @Schema(description = "状态：0-待处理，1-执行中，2-已完成")
    private Integer status;

    /**
     * 提交人用户ID。
     */
    @Schema(description = "提交人用户ID")
    private Long operator;
}
