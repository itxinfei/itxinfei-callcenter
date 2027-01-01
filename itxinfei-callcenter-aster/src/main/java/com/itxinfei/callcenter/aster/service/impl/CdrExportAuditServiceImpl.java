package com.itxinfei.callcenter.aster.service.impl;

import com.itxinfei.callcenter.aster.dbs.dao.cdr.mapper.CdrExportAuditMapper;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CdrExportAuditDO;
import com.itxinfei.callcenter.aster.service.ICdrExportAuditService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;

/**
 * CDR 导出审计服务实现：只落证据，任何异常都不能影响导出。
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Service
public class CdrExportAuditServiceImpl extends BaseServiceImpl<CdrExportAuditMapper, CdrExportAuditDO>
        implements ICdrExportAuditService {

    @Override
    public void record(Long userId, String userName, String querySummary, int rowCount, boolean plain) {
        try {
            CdrExportAuditDO row = new CdrExportAuditDO();
            // 逐行 set：父类 TenantEntity 的链式 setter 返回父类型，一路 chain 下来会丢子类方法
            row.setTenantCode(com.itxinfei.callcenter.platform.auth.utils.ShieldUtil.getTenantCode());
            row.setUserId(userId);
            row.setUserName(userName);
            row.setQuerySummary(querySummary);
            row.setRowCount(rowCount);
            row.setPlain(plain);
            save(row);
        } catch (Exception e) {
            // 审计写不进去也要让导出完成，只留日志；但明文导出的那行日志不能丢，便于事后追责
            log.error("[CDR导出审计] 写入失败 user={} rows={} plain={} summary={}", userId, rowCount, plain,
                    querySummary, e);
        }
    }
}
