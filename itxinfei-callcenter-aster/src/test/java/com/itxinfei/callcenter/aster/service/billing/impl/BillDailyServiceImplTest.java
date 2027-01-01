package com.itxinfei.callcenter.aster.service.billing.impl;

import com.itxinfei.callcenter.aster.dbs.entity.billing.CallBillDailyDO;
import com.itxinfei.callcenter.aster.dbs.entity.billing.CallLineRateDO;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 日终聚合纯函数：按租户+线路折叠、按费率取整计费、无费率不乱扣、无法归属的不计入。
 *
 * <p>与被测的 {@code summarize} 同包（包级可见），避免为测试把内部方法放开成 public。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
class BillDailyServiceImplTest {

    private final BillDailyServiceImpl service = new BillDailyServiceImpl(null, null, null);
    private static final LocalDate DAY = LocalDate.of(2026, 12, 29);

    private CallInfoDO call(String tenant, String channelLine, long durationSeconds) {
        CallInfoDO row = new CallInfoDO();
        row.setTenantCode(tenant);
        row.setChannelLine(channelLine);
        row.setAnswerTime(new Date(0L));
        row.setHangupTime(new Date(durationSeconds * 1000L));
        return row;
    }

    private CallLineRateDO rate(long targetId, int minSeconds, int roundSeconds,
                                long connectFeeFen, long perMinuteFeeFen) {
        CallLineRateDO rate = new CallLineRateDO();
        rate.setTenantCode("000001");
        rate.setDimension("TRUNK");
        rate.setTargetId(targetId);
        rate.setMinSeconds(minSeconds);
        rate.setRoundSeconds(roundSeconds);
        rate.setConnectFeeFen(connectFeeFen);
        rate.setPerMinuteFeeFen(perMinuteFeeFen);
        return rate;
    }

    private Map<String, CallLineRateDO> index(CallLineRateDO... rates) {
        Map<String, CallLineRateDO> map = new LinkedHashMap<>();
        for (CallLineRateDO rate : rates) {
            map.put(rate.getTenantCode() + "|" + rate.getTargetId(), rate);
        }
        return map;
    }

    @Test
    void aggregatesSameTrunkWithRateApplied() {
        // 59s -> 60s 计 1 分钟；61s -> 120s 计 2 分钟；接通费各 10 分、每分钟 30 分
        List<CallBillDailyDO> rows = service.summarize(List.of(
                call("000001", "trunk_5", 59L),
                call("000001", "trunk_5", 61L)),
                index(rate(5L, 6, 60, 10L, 30L)), DAY);

        assertThat(rows).hasSize(1);
        CallBillDailyDO row = rows.get(0);
        assertThat(row.getTenantCode()).isEqualTo("000001");
        assertThat(row.getDimension()).isEqualTo("TRUNK");
        assertThat(row.getTargetId()).isEqualTo(5L);
        assertThat(row.getBillDate()).isEqualTo(DAY);
        assertThat(row.getCallCount()).isEqualTo(2);
        assertThat(row.getTotalSeconds()).isEqualTo(120L);
        assertThat(row.getBillableSeconds()).isEqualTo(180L);
        assertThat(row.getAmountFen()).isEqualTo(110L);
        assertThat(row.getRecalculatedAt()).isNotNull();
    }

    @Test
    void missingRateKeepsSecondsButChargesZero() {
        List<CallBillDailyDO> rows = service.summarize(
                List.of(call("000001", "trunk_9", 30L)), index(), DAY);

        CallBillDailyDO row = rows.get(0);
        assertThat(row.getBillableSeconds()).isEqualTo(30L);
        assertThat(row.getAmountFen()).isZero();
    }

    @Test
    void differentTenantsAndTrunksAreSeparateRows() {
        Map<String, CallLineRateDO> index = index(
                rate(5L, 6, 60, 10L, 30L),
                rate(6L, 6, 60, 0L, 60L));
        CallLineRateDO tenant2 = rate(5L, 6, 60, 0L, 0L);
        tenant2.setTenantCode("000002");
        index.put("000002|5", tenant2);

        List<CallBillDailyDO> rows = service.summarize(List.of(
                call("000001", "trunk_5", 60L),
                call("000001", "trunk_6", 60L),
                call("000002", "trunk_5", 60L)),
                index, DAY);

        assertThat(rows).hasSize(3);
        assertThat(rows).extracting(CallBillDailyDO::getTenantCode)
                .containsExactlyInAnyOrder("000001", "000001", "000002");
    }

    @Test
    void callsWithoutTrunkOrTenantAreSkipped() {
        List<CallBillDailyDO> rows = service.summarize(List.of(
                call("000001", "not-a-trunk", 30L),
                call("000001", null, 30L),
                call(" ", "trunk_5", 30L)),
                index(rate(5L, 6, 60, 10L, 30L)), DAY);

        assertThat(rows).isEmpty();
    }

    @Test
    void zeroOrNegativeDurationIsNotBilled() {
        List<CallBillDailyDO> rows = service.summarize(List.of(
                call("000001", "trunk_5", 0L),
                call("000001", "trunk_5", -10L)),
                index(rate(5L, 6, 60, 10L, 30L)), DAY);

        CallBillDailyDO row = rows.get(0);
        assertThat(row.getCallCount()).isEqualTo(2);
        assertThat(row.getTotalSeconds()).isZero();
        assertThat(row.getBillableSeconds()).isZero();
        assertThat(row.getAmountFen()).isZero();
    }
}
