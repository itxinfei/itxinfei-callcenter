package com.itxinfei.callcenter.aster.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 录音保留治理配置（当前只做台账，不做物理删除）。
 *
 * <p>对象存储的 FileClient 只有 upload/fileUrl/getFileDetail，没有删除接口，
 * resource 服务也不在本仓库，因此首版任务是「扫出超期清单 + 输出台账」，
 * 物理删除待 resource 服务补充 delete 能力后再接。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Component
@ConfigurationProperties(prefix = "itxinfei-callcenter.record-retention")
public class RecordRetentionProperties {

    /**
     * 录音保留天数，超过即计入过期台账，默认 180
     */
    private int retentionDays = 180;

    /**
     * 扫描触发 cron（每天凌晨），默认 03:20
     */
    private String cron = "0 20 3 * * ?";

    /**
     * 台账抽样输出的文件 ID 条数上限，默认 50
     */
    private int sampleLimit = 50;

}
