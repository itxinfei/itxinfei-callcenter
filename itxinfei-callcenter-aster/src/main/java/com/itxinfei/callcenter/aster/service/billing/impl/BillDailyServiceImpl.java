package com.itxinfei.callcenter.aster.service.billing.impl;

import com.itxinfei.callcenter.aster.constants.BillingDimensionEnum;
import com.itxinfei.callcenter.aster.constants.CallTypeEnum;
import com.itxinfei.callcenter.aster.constants.TrunkEndpoint;
import com.itxinfei.callcenter.aster.dbs.dao.billing.CallBillDailyDao;
import com.itxinfei.callcenter.aster.dbs.dao.billing.CallLineRateDao;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallInfoDao;
import com.itxinfei.callcenter.aster.dbs.entity.billing.CallBillDailyDO;
import com.itxinfei.callcenter.aster.dbs.entity.billing.CallLineRateDO;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.service.billing.IBillDailyService;
import com.itxinfei.callcenter.aster.service.support.BillingDurationCalculator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.itxinfei.callcenter.platform.dbs.page.PaginationContext;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantBroker;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 日终账单实现。
 *
 * <p>维度口径：CDR 的 {@code channel_line} 是 Asterisk 端点 ID（{@code trunk_<id>}），
 * 故「线路」维度可用 {@link TrunkEndpoint#parse} 还原 targetId；「号码」维度当前 CDR 未落
 * 号码池条目 ID，暂不产出（见 docs/74 §三）。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BillDailyServiceImpl implements IBillDailyService {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final String KEY_SEP = "|";

    private final CallInfoDao callInfoDao;
    private final CallLineRateDao callLineRateDao;
    private final CallBillDailyDao callBillDailyDao;

    @Override
    public List<CallBillDailyDO> aggregate(LocalDate date) {
        if (date == null) {
            return List.of();
        }
        // 跨租户聚合：SQL 层不再自动注入 tenant_code 等值条件
        return TenantBroker.noneAs(() -> {
            Date start = Date.from(date.atStartOfDay(ZONE).toInstant());
            Date end = Date.from(date.plusDays(1).atStartOfDay(ZONE).toInstant());
            List<CallInfoDO> calls = callInfoDao.getMapper().selectListByQuery(Wrappers.getQueryWrapper()
                    .eq(CallInfoDO::getType, CallTypeEnum.OUT)
                    .ge(CallInfoDO::getCallTime, start)
                    .lt(CallInfoDO::getCallTime, end));
            if (calls.isEmpty()) {
                return List.of();
            }

            // 费率一次查全，按「租户|线路」建索引，避免逐通查库
            Map<String, CallLineRateDO> rateIndex = new LinkedHashMap<>();
            for (CallLineRateDO rate : callLineRateDao.listEnabledByDimension(BillingDimensionEnum.TRUNK.getCode())) {
                rateIndex.put(rate.getTenantCode() + KEY_SEP + rate.getTargetId(), rate);
            }
            return summarize(calls, rateIndex, date);
        });
    }

    /**
     * 纯聚合：把通话行折叠成账单行。抽出来便于单测（不碰库、不依赖 Spring）。
     *
     * @param calls     当日呼出通话（已过滤 type=OUT）
     * @param rateIndex 「租户|targetId」→ 启用费率
     * @param billDate  账单归属日期
     */
    List<CallBillDailyDO> summarize(List<CallInfoDO> calls, Map<String, CallLineRateDO> rateIndex, LocalDate billDate) {
        Map<String, CallBillDailyDO> grouped = new LinkedHashMap<>();
        Map<String, BillingDurationCalculator> calculators = new LinkedHashMap<>();
        int skippedNoTrunk = 0;
        int skippedNoTenant = 0;

        for (CallInfoDO call : calls) {
            String tenantCode = Fc.toStr(call.getTenantCode(), "");
            Long trunkId = TrunkEndpoint.parse(call.getChannelLine());
            if (Fc.isBlank(tenantCode)) {
                skippedNoTenant++;
                continue;
            }
            if (trunkId == null) {
                skippedNoTrunk++;
                continue;
            }
            long rawSeconds = durationSeconds(call.getAnswerTime(), call.getHangupTime());
            String key = tenantCode + KEY_SEP + trunkId;
            CallLineRateDO rate = rateIndex.get(key);
            // 无匹配费率：计费秒数按实际秒数记录、金额 0——宁可少扣不乱扣
            long billableSeconds = rawSeconds;
            long amountFen = 0L;
            if (rate != null) {
                BillingDurationCalculator calculator = calculators.computeIfAbsent(key,
                        k -> new BillingDurationCalculator(
                                intOr(rate.getMinSeconds(), BillingDurationCalculator.DEFAULT_MIN_SECONDS),
                                intOr(rate.getRoundSeconds(), BillingDurationCalculator.DEFAULT_ROUND_SECONDS)));
                billableSeconds = calculator.billableSeconds(rawSeconds);
                amountFen = calculator.amountFen(rawSeconds,
                        longOr(rate.getConnectFeeFen(), 0L), longOr(rate.getPerMinuteFeeFen(), 0L));
            }
            CallBillDailyDO row = grouped.get(key);
            if (row == null) {
                row = new CallBillDailyDO();
                row.setTenantCode(tenantCode);
                row.setBillDate(billDate);
                row.setDimension(BillingDimensionEnum.TRUNK.getCode());
                row.setTargetId(trunkId);
                row.setCallCount(0);
                row.setTotalSeconds(0L);
                row.setBillableSeconds(0L);
                row.setAmountFen(0L);
                grouped.put(key, row);
            }
            row.setCallCount(row.getCallCount() + 1);
            row.setTotalSeconds(row.getTotalSeconds() + rawSeconds);
            row.setBillableSeconds(row.getBillableSeconds() + billableSeconds);
            row.setAmountFen(row.getAmountFen() + amountFen);
        }
        if (skippedNoTrunk > 0 || skippedNoTenant > 0) {
            log.warn("[计费] 日终汇总跳过无法归属的通话：无线路标识 {} 条、无租户 {} 条", skippedNoTrunk, skippedNoTenant);
        }

        LocalDateTime now = LocalDateTime.now(ZONE);
        List<CallBillDailyDO> rows = new ArrayList<>(grouped.values());
        rows.forEach(row -> row.setRecalculatedAt(now));
        return rows;
    }

    @Override
    public int saveAll(List<CallBillDailyDO> rows) {
        if (rows == null || rows.isEmpty()) {
            return 0;
        }
        return TenantBroker.noneAs(() -> {
            int affected = 0;
            for (CallBillDailyDO row : rows) {
                CallBillDailyDO existing = callBillDailyDao.getOne(Wrappers.getQueryWrapper()
                        .eq(CallBillDailyDO::getTenantCode, row.getTenantCode())
                        .eq(CallBillDailyDO::getBillDate, row.getBillDate())
                        .eq(CallBillDailyDO::getDimension, row.getDimension())
                        .eq(CallBillDailyDO::getTargetId, row.getTargetId()));
                if (existing == null) {
                    if (callBillDailyDao.save(row)) {
                        affected++;
                    }
                    continue;
                }
                existing.setCallCount(row.getCallCount());
                existing.setTotalSeconds(row.getTotalSeconds());
                existing.setBillableSeconds(row.getBillableSeconds());
                existing.setAmountFen(row.getAmountFen());
                existing.setRecalculatedAt(row.getRecalculatedAt());
                if (callBillDailyDao.updateById(existing)) {
                    affected++;
                }
            }
            return affected;
        });
    }

    @Override
    public Pg<CallBillDailyDO> page(String month) {
        YearMonth ym = parseMonth(month);
        if (ym == null) {
            return Pg.of(0L, List.of());
        }
        return callBillDailyDao.getMapper().pageAs(PaginationContext.page(), Wrappers.getQueryWrapper()
                        .ge(CallBillDailyDO::getBillDate, ym.atDay(1))
                        .le(CallBillDailyDO::getBillDate, ym.atEndOfMonth())
                        .orderBy(CallBillDailyDO::getBillDate, false)
                        .orderBy(CallBillDailyDO::getTargetId, true),
                CallBillDailyDO.class);
    }

    @Override
    public long sumAmountFen(String month) {
        YearMonth ym = parseMonth(month);
        if (ym == null) {
            return -1L;
        }
        try {
            List<CallBillDailyDO> rows = callBillDailyDao.list(Wrappers.getQueryWrapper()
                    .select(CallBillDailyDO::getAmountFen)
                    .ge(CallBillDailyDO::getBillDate, ym.atDay(1))
                    .le(CallBillDailyDO::getBillDate, ym.atEndOfMonth()));
            return rows.stream()
                    .mapToLong(row -> row.getAmountFen() == null ? 0L : row.getAmountFen())
                    .sum();
        } catch (Exception e) {
            log.error("[计费] 汇总当月账单失败：month={}", month, e);
            return -1L;
        }
    }

    @Override
    public int rebuild(LocalDate date) {
        if (date == null) {
            return 0;
        }
        return TenantBroker.noneAs(() -> {
            callBillDailyDao.removeReal(Wrappers.getQueryWrapper()
                    .eq(CallBillDailyDO::getBillDate, date));
            return saveAll(aggregate(date));
        });
    }

    private YearMonth parseMonth(String month) {
        if (Fc.isBlank(month)) {
            return null;
        }
        try {
            return YearMonth.parse(month);
        } catch (java.time.format.DateTimeParseException e) {
            log.warn("[计费] 非法月份格式，按空处理：month={}", month);
            return null;
        }
    }

    /** 实际通话秒数：接听/挂断缺一或倒挂都记 0，与 CDR 列表口径一致。 */
    private long durationSeconds(Date answerTime, Date hangupTime) {
        if (answerTime == null || hangupTime == null) {
            return 0L;
        }
        long seconds = (hangupTime.getTime() - answerTime.getTime()) / 1000L;
        return Math.max(0L, seconds);
    }

    private int intOr(Integer value, int defaultValue) {
        return value == null ? defaultValue : value;
    }

    private long longOr(Long value, long defaultValue) {
        return value == null ? defaultValue : value;
    }
}
