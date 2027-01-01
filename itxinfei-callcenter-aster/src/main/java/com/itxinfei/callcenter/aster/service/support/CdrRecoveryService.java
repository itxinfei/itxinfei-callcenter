package com.itxinfei.callcenter.aster.service.support;

import cn.hutool.core.date.DateUtil;
import com.mybatisflex.core.tenant.TenantManager;
import com.itxinfei.callcenter.aster.utils.AsteriskChannelName;
import com.itxinfei.callcenter.aster.utils.PhoneMasker;
import com.itxinfei.callcenter.aster.constants.CallHangStateEnum;
import com.itxinfei.callcenter.aster.constants.CallOutTypeEnum;
import com.itxinfei.callcenter.aster.constants.CallStateEnum;
import com.itxinfei.callcenter.aster.constants.CallTypeEnum;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.AsteriskCdrDao;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallInfoDao;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallTransferInfoDao;
import com.itxinfei.callcenter.aster.dbs.dao.seat.CallSeatDao;
import com.itxinfei.callcenter.aster.dbs.entity.asterisk.AsteriskCdrDO;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallTransferInfoDO;
import com.itxinfei.callcenter.aster.dbs.entity.seat.CallSeatDO;
import com.itxinfei.callcenter.aster.utils.NumberRules;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantBroker;
import com.itxinfei.callcenter.platform.util.Fc;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Date;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * CDR 回捞：把 AGI 链路漏落库的通话按 Asterisk cdr 补回 {@code call_info} / {@code call_transfer_info}。
 *
 * <p>AGI 落库依赖 boot 进程在通话期间存活且流程走到 AGI；进程重启、流程绕开 AGI、回写线程池拒绝
 * 都会让真实发生的通话没有业务记录（录音也因此成孤儿对象）。Asterisk 自己的 cdr_odbc 始终在写，
 * 这里按滚动窗口扫 from-internal / outbound-dialer，按 linkedid 聚合后：</p>
 * <ul>
 *   <li>组内没有对应 {@code call_info.linked_id}：补一条主段（state=HANG，挂断状态按 disposition 映射）；</li>
 *   <li>组内非主腿：逐条写 {@code call_transfer_info}（按 uniqueid 幂等）。</li>
 * </ul>
 * <p>租户按主叫分机反查 {@code call_seat}，查不到再从通道名 {@code PJSIP/t{tenant}_} 解析，最后兜底 000000。
 * 全部写操作都在 {@link TenantBroker#runAs} 里做，由多租户插件自动填 tenant_code。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CdrRecoveryService {

    /** 通道名里的租户命名空间前缀，如 PJSIP/t000001_3002-00000185 */
    private static final Pattern TENANT_CHANNEL = Pattern.compile("t([0-9A-Za-z]{4,20})_");
    /** 网页拨号在 cdr.userfield 写的标记 */
    private static final String WEB_DIAL_MARK = "itxinfei-callcenter-ct-";
    /** 解析不出租户时的兜底，与 tb_core_tenant 默认租户一致 */
    private static final String DEFAULT_TENANT = "000000";
    /** 校正话单时间的阈值：cdr 结束时间比话单晚这么多才改，避免把毫秒级差异当成错误 */
    private static final long MIN_CORRECT_MILLIS = 1000L;

    private final AsteriskCdrDao asteriskCdrDao;
    private final CallInfoDao callInfoDao;
    private final CallTransferInfoDao callTransferInfoDao;
    private final CallSeatDao callSeatDao;

    /** 滚动窗口分钟数：每轮只回看最近 N 分钟，历史缺单不追 */
    @Value("${itxinfei-callcenter.cdr-recovery.window-minutes:10}")
    private int windowMinutes;

    /**
     * 执行一轮回捞。单组失败不影响其它组，整轮异常由调度器兜住。
     */
    public void recover() {
        Date now = new Date();
        Date from = new Date(now.getTime() - windowMinutes * 60_000L);
        // 先用坐席侧 context 的窗口话单定位组，再按 linkedid/uniqueid 回查整通全部腿（含 conf-enter 等），
        // 否则同组的非坐席腿缺失会让主段取错腿
        List<AsteriskCdrDO> seeds = asteriskCdrDao.listSeeds(from, now);
        if (seeds.isEmpty()) {
            return;
        }
        Set<String> keys = seeds.stream()
                .map(this::groupKey)
                .filter(Fc::isNotBlank)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        List<AsteriskCdrDO> rows = asteriskCdrDao.listByKeys(keys);
        if (rows.isEmpty()) {
            return;
        }
        Map<String, List<AsteriskCdrDO>> groups = rows.stream()
                .filter(r -> Fc.isNotBlank(r.getUniqueId()))
                .collect(Collectors.groupingBy(this::groupKey,
                        LinkedHashMap::new, Collectors.toList()));
        int recovered = 0;
        int transfers = 0;
        int corrected = 0;
        for (List<AsteriskCdrDO> legs : groups.values()) {
            try {
                int[] result = recoverGroup(legs);
                recovered += result[0];
                transfers += result[1];
                corrected += result[2];
            } catch (Exception e) {
                log.warn("[CdrRecovery] 单组回捞失败，跳过本组==>>linkedid={}, error={}",
                        groupKey(legs.get(0)), e.getMessage(), e);
            }
        }
        log.info("[CdrRecovery] 窗口扫描完成==>>窗口=[{}, {}], 话单腿={}, 组={}, 补主段={}, 补转接段={}, 校正时长={}",
                DateUtil.formatDateTime(from), DateUtil.formatDateTime(now), rows.size(), groups.size(), recovered, transfers, corrected);
    }

    /**
     * 回捞一组（同一通）。返回 [补主段数, 补转接段数]。
     */
    private int[] recoverGroup(List<AsteriskCdrDO> legs) {
        // 主段优先取「uniqueid==linkedid 且属于坐席侧 context」的腿；整组没有主腿时退而取坐席侧第一条，
        // 再退到任意第一条（组里可能只有 conf-enter 这类非坐席腿）
        AsteriskCdrDO main = legs.stream()
                .filter(l -> l.getUniqueId().equals(l.getLinkedId()) && isSeedContext(l))
                .findFirst()
                .orElseGet(() -> legs.stream().filter(this::isSeedContext).findFirst().orElse(legs.get(0)));
        String tenantCode = resolveTenant(main);
        String linkedKey = groupKey(main);
        // 匹配话单只认 linkedid：linkedid 全局唯一，带上租户反而会漏。cdr 侧租户是按分机/通道名猜的，
        // 猜错（实测出现过脏值）时同一通电话会被补成第二单，后台通话记录直接翻倍。
        CallInfoDO existing = TenantManager.withoutTenantCondition(() -> callInfoDao.getOne(
                Wrappers.getQueryWrapper().eq(CallInfoDO::getLinkedId, linkedKey)));
        if (existing != null && Fc.isNotBlank(existing.getTenantCode())) {
            tenantCode = existing.getTenantCode();
        }
        return TenantBroker.applyAs(tenantCode, tenant -> {
            int recovered = 0;
            int transfers = 0;
            int corrected = 0;
            CallInfoDO callInfo = existing;
            if (callInfo == null) {
                callInfo = buildCallInfo(main);
                // 显式写租户：留空时由多租户插件填充，实测填出过 tb_core_tenant 里不存在的脏值
                callInfo.setTenantCode(tenant);
                callInfoDao.save(callInfo);
                recovered++;
                log.info("[CdrRecovery] 补主段==>>linkedid={}, tenant={}, type={}, phone={}, disposition={}",
                        callInfo.getLinkedId(), tenant, callInfo.getType(), PhoneMasker.mask(callInfo.getPhone()), callInfo.getHangupCause());
            } else if (correctDurations(callInfo, main)) {
                callInfoDao.updateById(callInfo);
                corrected++;
                log.info("[CdrRecovery] 校正话单时间==>>linkedid={}, answer={}, hangup={}, cause={}",
                        callInfo.getLinkedId(), DateUtil.formatDateTime(callInfo.getAnswerTime()),
                        DateUtil.formatDateTime(callInfo.getHangupTime()), callInfo.getHangupCause());
            }
            for (AsteriskCdrDO leg : legs) {
                if (leg.getUniqueId().equals(main.getUniqueId())) {
                    continue;
                }
                // 只补真正落到坐机上的转接段：被叫是分机号才写。AI 会议/录音的内部资源腿
                // （itxinfei-callcenter_c_*、Local/*）不是转接，写进来只会污染转接列表
                if (!NumberRules.isExtension(leg.getDst())) {
                    continue;
                }
                if (callTransferInfoDao.existsByField(CallTransferInfoDO::getUniqueId, leg.getUniqueId())) {
                    continue;
                }
                // AGI 收尾时已实时写过同一分机的转接记录（unique_id 留空），别再补一条重复的
                if (callTransferInfoDao.getOne(Wrappers.getQueryWrapper()
                        .eq(CallTransferInfoDO::getCallInfoId, callInfo.getId())
                        .eq(CallTransferInfoDO::getExtension, cleanExtension(leg.getDst()))
                        .isNull(CallTransferInfoDO::getUniqueId)) != null) {
                    continue;
                }
                callTransferInfoDao.save(buildTransfer(leg, callInfo.getId()));
                transfers++;
                log.info("[CdrRecovery] 补转接段==>>linkedid={}, uniqueId={}, extension={}, disposition={}",
                        leg.getLinkedId(), leg.getUniqueId(), leg.getDst(), leg.getDisposition());
            }
            return new int[]{recovered, transfers, corrected};
        });
    }

    /**
     * 用 Asterisk cdr 校正已存在话单的时间点。
     * <p>AGI 记录的挂断时刻是「机器人流程结束那一刻」，不是通道真正释放的时刻：Local 机器人通道要等
     * 被叫腿释放才结束，实测话单算出 5 秒、cdr 的 billsec 却是 16 秒。这里只在 cdr 更晚结束时校正
     * 开始/接通/挂断三个时间点，挂断状态与结果码仍以 AGI 链路为准，避免把业务口径改坏。</p>
     *
     * @param callInfo 已存在的话单
     * @param main     cdr 主腿
     * @return 是否发生了校正
     */
    private boolean correctDurations(CallInfoDO callInfo, AsteriskCdrDO main) {
        Date end = main.getEnd();
        // 话单还没挂断、或 cdr 不比话单更晚，都不动：正常偏差就保留 AGI 的原始时刻
        if (end == null || callInfo.getHangupTime() == null) {
            return false;
        }
        if (end.getTime() - callInfo.getHangupTime().getTime() < MIN_CORRECT_MILLIS) {
            return false;
        }
        callInfo.setHangupTime(end);
        if (main.getAnswer() != null
                && (callInfo.getAnswerTime() == null || callInfo.getAnswerTime().after(main.getAnswer()))) {
            callInfo.setAnswerTime(main.getAnswer());
        }
        if (main.getStart() != null && callInfo.getCallTime() != null && callInfo.getCallTime().after(main.getStart())) {
            callInfo.setCallTime(main.getStart());
        }
        return true;
    }

    /**
     * 主段记录。呼叫类型按被叫是否为分机判定：分机互拨记 INNER（口径同 call_info.type），其余记 OUT。
     */
    private CallInfoDO buildCallInfo(AsteriskCdrDO main) {
        boolean inner = NumberRules.isExtension(main.getSrc()) && Fc.isNotBlank(main.getDst())
                && main.getSrc().equals(main.getDst());
        CallInfoDO call = new CallInfoDO()
                .setType(inner ? CallTypeEnum.INNER : CallTypeEnum.OUT)
                .setPhone(inner ? main.getSrc() : cleanDial(main.getDst()))
                .setExtension(inner ? main.getDst() : cleanExtension(main.getSrc()))
                .setLinkedId(Fc.isBlank(main.getLinkedId()) ? main.getUniqueId() : main.getLinkedId())
                .setChannelName(AsteriskChannelName.limit(main.getChannel(), 255))
                .setContext(main.getDcontext())
                .setState(CallStateEnum.HANG)
                .setIsTransfer(Boolean.FALSE)
                .setCallTime(main.getStart())
                .setAnswerTime(main.getAnswer())
                .setHangupTime(main.getEnd())
                .setHangupCause(main.getDisposition())
                .setHangupState(mapHangState(main.getDisposition(), main.getBillSec()));
        if (!inner) {
            call.setOutType(Fc.isNotBlank(main.getUserField()) && main.getUserField().contains(WEB_DIAL_MARK)
                    ? CallOutTypeEnum.OUT_WEB
                    : CallOutTypeEnum.OUT);
        }
        return call;
    }

    /**
     * 转接段记录。挂断方 cdr 判不出，{@code hangupExt} 留空不编造。
     */
    private CallTransferInfoDO buildTransfer(AsteriskCdrDO leg, Long callInfoId) {
        return new CallTransferInfoDO()
                .setCallInfoId(callInfoId)
                .setExtension(cleanExtension(leg.getDst()))
                .setUniqueId(leg.getUniqueId())
                .setState(CallStateEnum.HANG)
                .setReadyTime(leg.getStart())
                .setAnswerTime(leg.getAnswer())
                .setHangupTime(leg.getEnd())
                .setHangupCause(leg.getDisposition())
                .setHangupState(mapHangState(leg.getDisposition(), leg.getBillSec()));
    }

    /** cdr disposition → call_info.hangup_state，口径与外呼链路 unansweredState 保持一致 */
    private CallHangStateEnum mapHangState(String disposition, Integer billsec) {
        String d = disposition == null ? "" : disposition.trim().toUpperCase();
        switch (d) {
            case "ANSWERED":
                return billsec != null && billsec > 0 ? CallHangStateEnum.NORMALLY : CallHangStateEnum.UN_ANSWER;
            case "NO ANSWER":
            case "NOANSWER":
                return CallHangStateEnum.NO_ANSWER;
            case "BUSY":
                return CallHangStateEnum.BUSY;
            case "CANCEL":
                return CallHangStateEnum.REJECTED;
            case "CHANUNAVAIL":
            case "CONGESTION":
            case "FAILED":
                return CallHangStateEnum.EMPTY;
            default:
                return CallHangStateEnum.UN_ANSWER;
        }
    }

    /**
     * 租户解析：分机唯一命中 call_seat → 通道名前缀 → 000000。
     */
    private String resolveTenant(AsteriskCdrDO main) {
        String extension = cleanExtension(main.getSrc());
        if (extension != null) {
            try {
                List<CallSeatDO> seats = TenantManager.withoutTenantCondition(() ->
                        callSeatDao.list(Wrappers.getQueryWrapper().eq(CallSeatDO::getExtension, extension)));
                if (seats.size() == 1 && Fc.isNotBlank(seats.get(0).getTenantCode())) {
                    return seats.get(0).getTenantCode();
                }
            } catch (Exception e) {
                log.warn("[CdrRecovery] 分机反查坐席失败，走通道名兜底==>>extension={}, error={}", extension, e.getMessage());
            }
        }
        String tenant = tenantFromChannel(main.getChannel());
        if (tenant == null) {
            tenant = tenantFromChannel(main.getDstChannel());
        }
        return tenant == null ? DEFAULT_TENANT : tenant;
    }

    private String tenantFromChannel(String channel) {
        if (Fc.isBlank(channel)) {
            return null;
        }
        Matcher matcher = TENANT_CHANNEL.matcher(channel);
        return matcher.find() ? matcher.group(1) : null;
    }

    /** 合法分机号才往 extension 字段写，避免把 Local 通道名之类的字符串塞进去 */
    private String cleanExtension(String value) {
        return NumberRules.isExtension(value) ? value.trim() : null;
    }

    /** 可拨号码清洗，同外呼落库口径 */
    private String cleanDial(String phone) {
        if (Fc.isBlank(phone)) {
            return null;
        }
        String clean = phone.replaceAll("[^0-9*#+]", "");
        return clean.isEmpty() ? null : clean;
    }

    /** 组键：优先 linkedid，缺失时退 uniqueid */
    private String groupKey(AsteriskCdrDO leg) {
        return Fc.isBlank(leg.getLinkedId()) ? leg.getUniqueId() : leg.getLinkedId();
    }

    private boolean isSeedContext(AsteriskCdrDO leg) {
        return AsteriskCdrDao.SEED_CONTEXTS.contains(leg.getDcontext());
    }
}
