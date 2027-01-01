package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.aster.config.RecordRetentionProperties;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallInfoDao;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallTransferInfoDao;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallTransferInfoDO;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.tenant.TenantManager;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 录音保留台账扫描（每天一次）。
 *
 * <p>扫出「通话时间早于保留期」且已有录音文件的记录，输出数量与抽样文件 ID，供合规审计与容量治理使用。
 * 当前只做台账——对象存储侧没有删除接口，物理删除待 resource 服务补充 delete 能力后再接。</p>
 *
 * <p>扫描跨全部租户（台账本身不区分租户），查询显式忽略租户条件。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
public class RecordRetentionScanner {

    private final CallInfoDao callInfoDao;
    private final CallTransferInfoDao callTransferInfoDao;
    private final RecordRetentionProperties properties;

    public RecordRetentionScanner(CallInfoDao callInfoDao,
                                  CallTransferInfoDao callTransferInfoDao,
                                  RecordRetentionProperties properties) {
        this.callInfoDao = callInfoDao;
        this.callTransferInfoDao = callTransferInfoDao;
        this.properties = properties;
    }

    /**
     * 每天 03:20 触发（可用 itxinfei-callcenter.record-retention.cron 覆盖）。
     */
    @Scheduled(cron = "${itxinfei-callcenter.record-retention.cron:0 20 3 * * ?}")
    @SchedulerLock(name = "RecordRetentionScanner#scan")
    public void scan() {
        LocalDate cutoff = LocalDate.now().minusDays(properties.getRetentionDays());
        Date cutoffTime = Date.from(cutoff.atStartOfDay(ZoneId.systemDefault()).toInstant());
        try {
            scanCallInfo(cutoff, cutoffTime);
        } catch (Exception e) {
            log.error("[录音保留台账] call_info 扫描异常", e);
        }
        try {
            scanTransferInfo(cutoff, cutoffTime);
        } catch (Exception e) {
            log.error("[录音保留台账] call_transfer_info 扫描异常", e);
        }
    }

    private void scanCallInfo(LocalDate cutoff, Date cutoffTime) {
        QueryWrapper countWrapper = Wrappers.getQueryWrapper()
                .isNotNull(CallInfoDO::getFileId)
                .lt(CallInfoDO::getCallTime, cutoffTime);
        long total = TenantManager.withoutTenantCondition(() -> callInfoDao.count(countWrapper));
        if (total <= 0) {
            log.info("[录音保留台账] call_info 无超期录音（cutoff={}）", cutoff);
            return;
        }
        List<String> sample = TenantManager.withoutTenantCondition(() -> callInfoDao.list(
                Wrappers.getQueryWrapper()
                        .isNotNull(CallInfoDO::getFileId)
                        .lt(CallInfoDO::getCallTime, cutoffTime)
                        .limit(properties.getSampleLimit())
                        .select(CallInfoDO::getFileId)))
                .stream().map(CallInfoDO::getFileId).collect(Collectors.toList());
        log.info("[录音保留台账] call_info 超期录音 {} 条（cutoff={}），抽样 fileId={}", total, cutoff, sample);
    }

    private void scanTransferInfo(LocalDate cutoff, Date cutoffTime) {
        QueryWrapper countWrapper = Wrappers.getQueryWrapper()
                .isNotNull(CallTransferInfoDO::getFileId)
                .lt(CallTransferInfoDO::getReadyTime, cutoffTime);
        long total = TenantManager.withoutTenantCondition(() -> callTransferInfoDao.count(countWrapper));
        if (total <= 0) {
            log.info("[录音保留台账] call_transfer_info 无超期录音（cutoff={}）", cutoff);
            return;
        }
        List<String> sample = TenantManager.withoutTenantCondition(() -> callTransferInfoDao.list(
                Wrappers.getQueryWrapper()
                        .isNotNull(CallTransferInfoDO::getFileId)
                        .lt(CallTransferInfoDO::getReadyTime, cutoffTime)
                        .limit(properties.getSampleLimit())
                        .select(CallTransferInfoDO::getFileId)))
                .stream().map(CallTransferInfoDO::getFileId).collect(Collectors.toList());
        log.info("[录音保留台账] call_transfer_info 超期录音 {} 条（cutoff={}），抽样 fileId={}", total, cutoff, sample);
    }
}
