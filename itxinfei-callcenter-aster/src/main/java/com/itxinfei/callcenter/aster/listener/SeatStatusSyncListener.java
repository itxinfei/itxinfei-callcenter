package com.itxinfei.callcenter.aster.listener;

import com.mybatisflex.core.tenant.TenantManager;
import com.itxinfei.callcenter.aster.constants.SeatStatusEnum;
import com.itxinfei.callcenter.aster.dbs.dao.seat.CallSeatDao;
import com.itxinfei.callcenter.aster.dbs.entity.seat.CallSeatDO;
import com.itxinfei.callcenter.aster.service.support.SeatQueueAvailability;
import com.itxinfei.callcenter.aster.service.support.SeatStateLogRecorder;
import com.itxinfei.callcenter.aster.utils.AsteriskChannelName;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.asteriskjava.manager.ManagerConnection;
import org.asteriskjava.manager.ManagerConnectionState;
import org.asteriskjava.manager.action.CommandAction;
import org.asteriskjava.manager.event.BridgeEvent;
import org.asteriskjava.manager.event.HangupEvent;
import org.asteriskjava.manager.response.ManagerResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.aster.internal.ami.annotation.AmiEvent;
import com.itxinfei.callcenter.aster.internal.ami.annotation.AmiListener;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.util.Fc;
import net.javacrumbs.shedlock.core.DefaultLockingTaskExecutor;
import net.javacrumbs.shedlock.core.LockConfiguration;
import net.javacrumbs.shedlock.core.LockProvider;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 坐席通话状态同步（BUSY / AFTER_CALL）。
 *
 * <p>解决的问题：坐席状态原来只有 离线 / 空闲 / 小休 三态，通话中后台仍显示"空闲"，
 * 看板和班长看到的在岗人数是假的，后续按状态挑人的派单也没法做——一个正在通话的坐席
 * 会被当成可接单。</p>
 *
 * <p>处理策略：
 * <ul>
 *     <li>每 {@code call.seat.channel-scan-ms} 毫秒读一次 {@code core show channels concise}，
 *         坐席端点有通道处于 Up 即置"通话中"；Up 消失后置"话后处理"；</li>
 *     <li>话后处理超过 {@code call.seat.acw-seconds} 秒自动回空闲（默认 30 秒，配 0 表示不自动回收，靠坐席手动恢复）；</li>
 *     <li>没签入的坐席（离线）不参与，避免把散打的话机状态写进系统；</li>
 *     <li>{@code Bridge} / {@code Hangup} 事件的处理方法保留，事件能到就实时置态，到不了由上面的扫描兜底。</li>
     *     <li>快照连续不可用（AMI 断连/命令超时；无通话时的空输出属正常，不计入）达到阈值后进入兜底模式：BUSY 超过
 *         {@code call.seat.busy-ttl-seconds} 仍未拿到通道确认的坐席强制转话后处理，避免永久卡死（CC-P2-02）。</li>
 *     <li>空快照（当前无任何通道）本身是有效对账结果：库里的 BUSY 一律视为幽灵态回收为话后处理，
 *         否则一次 AMI 空输出就会让卡死坐席永远无法自愈。</li>
 * </ul>
 * 会议（ConfBridge）里的坐席通道同样是 Up，会被记为通话中。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Order(45)
@Component
@RequiredArgsConstructor
@AmiListener({BridgeEvent.class, HangupEvent.class})
public class SeatStatusSyncListener {

    private final CallSeatDao callSeatDao;
    private final SeatQueueAvailability seatQueueAvailability;
    private final SeatStateLogRecorder seatStateLogRecorder;
    private final ObjectProvider<ManagerConnection> managerConnectionProvider;
    private final LockProvider lockProvider;
    /**
     * 多实例只允许一个节点做坐席状态对账：两个实例同时读同一份通道快照、写同一批坐席行，
     * 会互相覆盖状态（进程内的 busySince/afterCallSince 也只在各自 JVM 里成立）。
     */
    private DefaultLockingTaskExecutor lockingTaskExecutor;
    /**
     * 自己拉线程扫描，不依赖 Spring 的 @Scheduled：
     * 定时任务开关挂在 aster 的启动类上，boot 入口不一定加载到，靠它容易静默不跑。
     */
    private final ScheduledExecutorService scanner = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "seat-status-scan");
        thread.setDaemon(true);
        return thread;
    });

    @PostConstruct
    public void startSeatStatusScan() {
        this.lockingTaskExecutor = new DefaultLockingTaskExecutor(lockProvider);
        scanner.scheduleWithFixedDelay(this::scanRound, 3000L, scanMillis, TimeUnit.MILLISECONDS);
    }

    @PreDestroy
    public void stopSeatStatusScan() {
        scanner.shutdownNow();
    }

    /** 一轮扫描：刷新通话中/话后处理，再回收超时的话后处理；多实例下只由一个节点执行 */
    private void scanRound() {
        // 显式按 Runnable 消歧：否则方法引用同时匹配 executeWithLock 的 Runnable / Task 两个重载
        lockingTaskExecutor.executeWithLock((Runnable) this::scanRoundInLock, lockConfiguration());
    }

    /**
     * 对账锁配置：锁名固定，抢不到即跳过本轮。
     * lockAtLeastFor=1s 防止未抢到锁的节点在锁释放瞬间又立刻反抢，把对账频率放大。
     */
    private LockConfiguration lockConfiguration() {
        Instant now = Instant.now();
        return new LockConfiguration(now, "SeatStatusSyncListener#scan",
                Duration.ofMinutes(10), Duration.ofSeconds(1));
    }

    private void scanRoundInLock() {
        try {
            syncByChannels();
        } catch (Exception exception) {
            log.warn("[SeatStatus] 通道扫描失败: {}", exception.getMessage());
        }
        try {
            releaseAfterCall();
        } catch (Exception exception) {
            log.warn("[SeatStatus] 话后处理回收失败: {}", exception.getMessage());
        }
    }

    /**
     * 话后处理开始时刻，key 为坐席 ID。
     * 只在进程内维护：重启后没人知道话后处理是从什么时候开始的，启动对账统一回收。
     */
    private final Map<Long, Long> afterCallSince = new ConcurrentHashMap<>();

    /** 进入 BUSY 的时刻，key 为坐席 ID；用于快照长期不可用时的超时兜底 */
    private final Map<Long, Long> busySince = new ConcurrentHashMap<>();

    /** BUSY 超时兜底阈值（秒）：快照持续不可用时，超过该时长未获通道确认的 BUSY 强制转话后处理 */
    @Value("${call.seat.busy-ttl-seconds:900}")
    private int busyTtlSeconds;

    /** 连续多少轮快照不可用后启用 BUSY 超时兜底 */
    @Value("${call.seat.scan-fail-threshold:3}")
    private int scanFailThreshold;

    /** 快照失败告警间隔（轮），避免每 4s 刷一条 */
    @Value("${call.seat.scan-fail-log-interval:10}")
    private int failLogInterval;

    private final AtomicInteger scanFailCount = new AtomicInteger();

    private volatile boolean fallbackNotified = false;

    /** 话后处理时长，0 表示不自动回收 */
    @Value("${call.seat.acw-seconds:30}")
    private int acwSeconds;

    /** 通道扫描间隔，毫秒；太小会刷 AMI，太大会让状态更新迟钝 */
    @Value("${call.seat.channel-scan-ms:4000}")
    private long scanMillis;

    @AmiEvent(BridgeEvent.class)
    public void onBridge(BridgeEvent event) {
        if (!event.isLink()) {
            return;
        }
        try {
            markBusy(endpointOf(event.getChannel1()), event.getChannel1());
            markBusy(endpointOf(event.getChannel2()), event.getChannel2());
        } catch (Exception exception) {
            // AMI 分发线程不能因为状态同步失败中断
            log.warn("[SeatStatus] 桥接事件同步坐席状态失败: {}", exception.getMessage());
        }
    }

    @AmiEvent(HangupEvent.class)
    public void onHangup(HangupEvent event) {
        try {
            markAfterCall(endpointOf(event.getChannel()), event.getChannel());
        } catch (Exception exception) {
            log.warn("[SeatStatus] 挂断事件同步坐席状态失败: {}", exception.getMessage());
        }
    }

    /**
     * 以 Asterisk 实际通道为准刷新坐席状态，每 {@code call.seat.channel-scan-ms} 毫秒一轮。
     *
     * <p>为什么不只靠 AMI 事件：Asterisk 12 起桥接改走 BridgeEnter/BridgeLeave，asterisk-java
     * 的兼容层要靠 {@code core show bridges} 补元数据，补不到就直接把事件丢掉（日志里反复出现
     * "Cant find bridge for id"）。实测真实通话已桥接完成，{@code Bridge} 与 {@code Hangup}
     * 两个监听方法一条都没进，状态一次没变。所以这里改成读通道快照：
     * 有 {@code PJSIP/<endpoint>} 处于 Up 即通话中，Up 消失即通话结束。</p>
     *
     * <p>判断口径的代价：坐席摘机但还没拨通也算"通话中"，对看板和队列派单来说"占用中"
     * 这个结论是对的，所以接受。</p>
     */
    private void syncByChannels() {
        ManagerConnection connection = managerConnectionProvider.getIfAvailable();
        if (connection == null || connection.getState() != ManagerConnectionState.CONNECTED) {
            onSnapshotUnavailable("AMI 未连接");
            return;
        }
        String snapshot;
        try {
            ManagerResponse response = connection.sendAction(new CommandAction("core show channels concise"), 5000L);
            // CLI 输出在 output 字段；getResponse() 只有 "Success" 状态字，不是通道快照
            snapshot = response == null ? null : response.getOutput();
        } catch (Exception exception) {
            onSnapshotUnavailable("读取超时/异常: " + exception.getMessage());
            return;
        }
        onSnapshotAvailable();
        Set<String> talking = talkingEndpoints(snapshot);
        for (String endpoint : talking) {
            markBusy(endpoint, "PJSIP/" + endpoint);
        }
        // 快照里没有该坐席的通道即视为通话结束。空快照（无通话时 AMI 实测返回 `Output: \r\n`）
        // 是合法的零通道，必须照样对账：库里的 BUSY 在零通道下必然是幽灵态，不回收就永久卡死
        // （实测：呼入挂断后 MT0003 BUSY 无人回收）。若个别场景真是输出丢失，代价也只是
        // 坐席被短暂置话后处理并在 ACW 后自动回空闲，远小于卡死。
        markAfterCallByChannels(talking);
    }

    /** 快照可用：清失败计数；从兜底模式恢复时留一条 info，避免长期静默 */
    private void onSnapshotAvailable() {
        int failed = scanFailCount.get();
        if (failed > 0) {
            log.info("[SeatStatus] 通道快照恢复，此前连续不可用 {} 轮", failed);
            scanFailCount.set(0);
            fallbackNotified = false;
        }
    }

    /**
     * 快照不可用（AMI 未连接 / 命令超时 / 输出为空）：累计失败轮次并告警。
     *
     * <p>为什么必须管：回收链路的唯一驱动就是这个扫描，旧代码只在 debug 打一条然后静默跳过；
     * AMI 泵被 listener 拖住时（CC-P2-03）扫描会持续失败，BUSY 因此永久卡死（CC-P2-02）。
     * 连续失败到阈值后转入兜底模式，用 BUSY 超时把卡死的坐席放掉。</p>
     */
    private void onSnapshotUnavailable(String reason) {
        int failed = scanFailCount.incrementAndGet();
        if (failed == 1 || failed % Math.max(1, failLogInterval) == 0) {
            log.warn("[SeatStatus] 通道快照不可用（第 {} 轮）==>>{}；连续 {} 轮后按 BUSY 超时兜底回收",
                    failed, reason, scanFailThreshold);
        }
        if (failed >= scanFailThreshold && !fallbackNotified) {
            fallbackNotified = true;
            log.warn("[SeatStatus] 通道快照连续 {} 轮不可用，进入 BUSY 超时兜底模式（阈值 {}s）", failed, busyTtlSeconds);
            forceReleaseStaleBusy();
        }
    }

    /**
     * BUSY 超时兜底：仅在快照持续不可用时生效，超过 {@code call.seat.busy-ttl-seconds}
     * 仍没拿到通道确认的 BUSY 坐席强制转话后处理，交给既有话后处理回收回空闲。
     */
    private void forceReleaseStaleBusy() {
        long deadline = System.currentTimeMillis() - busyTtlSeconds * 1000L;
        List<CallSeatDO> seats = TenantManager.withoutTenantCondition(() -> callSeatDao.list(
                Wrappers.getQueryWrapper().eq(CallSeatDO::getStatus, SeatStatusEnum.BUSY.getValue())));
        if (seats == null || seats.isEmpty()) {
            return;
        }
        for (CallSeatDO seat : seats) {
            Long since = busySince.get(seat.getId());
            if (since == null || since > deadline) {
                continue;
            }
            Integer from = seat.getStatus().getValue();
            seat.setStatus(SeatStatusEnum.AFTER_CALL);
            TenantManager.withoutTenantCondition(() -> callSeatDao.updateById(seat));
            seatStateLogRecorder.record(seat, from);
            afterCallSince.put(seat.getId(), System.currentTimeMillis());
            busySince.remove(seat.getId());
            seatQueueAvailability.sync(seat);
            log.warn("[SeatStatus] 坐席 {}（分机 {}）BUSY 超过 {}s 未获通道确认，强制转话后处理",
                    seat.getSeatNo(), seat.getExtension(), busyTtlSeconds);
        }
    }

    /**
     * 从 {@code core show channels concise} 输出里挑出处于 Up 的 PJSIP 端点。
     *
     * <p>实测行格式是 {@code Channel!Context!Extension!Number!State!Application!Data!...}，
     * 例如 {@code PJSIP/88888888-00000011!s@inbound-dialer!s!1!Up!Wait!15}，
     * State 在第 5 列（下标 4），不是第 4 列。</p>
     *
     * <p>包级可见：解析口径最容易写错（列位置、前缀、大小写），单独由单元测试钉住。</p>
     */
    Set<String> talkingEndpoints(String snapshot) {
        Set<String> endpoints = new HashSet<>();
        if (Fc.isBlank(snapshot)) {
            return endpoints;
        }
        for (String line : snapshot.split("\n")) {
            String[] parts = line.trim().split("!");
            if (parts.length < 5 || !parts[0].startsWith("PJSIP/")) {
                continue;
            }
            if (!"Up".equalsIgnoreCase(parts[4].trim())) {
                continue;
            }
            String endpoint = endpointOf(parts[0]);
            if (Fc.isNotBlank(endpoint)) {
                endpoints.add(endpoint);
            }
        }
        return endpoints;
    }

    /**
     * 强制复位前的对账：快照可用且该端点仍有 Up 通道，说明确实存在真实通话，不允许复位。
     *
     * <p>AMI 拿不到快照（未连接/超时/空输出）时返回 false —— 这正是 CC-P2-02 要放掉卡死坐席的场景，
     * 不能因为对账失败把唯一的人工出口也堵死。</p>
     *
     * <p>public：服务层（不同包）强制复位前要做这道对账；判断口径与 {@link #talkingEndpoints(String)} 一致，单独由单测钉住。</p>
     */
    public boolean endpointTalkingNow(String endpointId) {
        if (Fc.isBlank(endpointId)) {
            return false;
        }
        ManagerConnection connection = managerConnectionProvider.getIfAvailable();
        if (connection == null || connection.getState() != ManagerConnectionState.CONNECTED) {
            return false;
        }
        try {
            ManagerResponse response = connection.sendAction(new CommandAction("core show channels concise"), 5000L);
            String snapshot = response == null ? null : response.getOutput();
            if (Fc.isBlank(snapshot)) {
                return false;
            }
            return talkingEndpoints(snapshot).contains(endpointId);
        } catch (Exception exception) {
            log.warn("[SeatStatus] 强制复位对账读取通道快照失败，按无真实通话处理: {}", exception.getMessage());
            return false;
        }
    }

    /**
     * 强制复位后同步进程内计时标记：清掉 BUSY 起点；
     * 目标是话后处理时放入 ACW 回收窗口，否则这个坐席会永远停在话后处理。
     */
    public void onForceReset(CallSeatDO seat, SeatStatusEnum target) {
        Long seatId = seat.getId();
        busySince.remove(seatId);
        if (target == SeatStatusEnum.AFTER_CALL) {
            afterCallSince.put(seatId, System.currentTimeMillis());
        } else {
            afterCallSince.remove(seatId);
        }
    }

    /** 库里的"通话中"坐席在通道快照里已经找不到通道，说明通话结束 */
    private void markAfterCallByChannels(Set<String> talking) {
        List<CallSeatDO> seats = TenantManager.withoutTenantCondition(() -> callSeatDao.list(
                Wrappers.getQueryWrapper().eq(CallSeatDO::getStatus, SeatStatusEnum.BUSY.getValue())));
        if (seats == null || seats.isEmpty()) {
            return;
        }
        for (CallSeatDO seat : seats) {
            if (Fc.isNotBlank(seat.getEndpointId()) && talking.contains(seat.getEndpointId())) {
                continue;
            }
            Integer from = seat.getStatus() == null ? null : seat.getStatus().getValue();
            seat.setStatus(SeatStatusEnum.AFTER_CALL);
            TenantManager.withoutTenantCondition(() -> callSeatDao.updateById(seat));
            seatStateLogRecorder.record(seat, from);
            afterCallSince.put(seat.getId(), System.currentTimeMillis());
            busySince.remove(seat.getId());
            // 话后处理期间暂停队列派单，否则客户会在坐席刚挂机时被立刻派进来
            seatQueueAvailability.sync(seat);
            log.info("[SeatStatus] 坐席 {}（分机 {}）进入话后处理==>>通道已消失", seat.getSeatNo(), seat.getExtension());
        }
    }

    /** 话后处理超时自动回空闲，避免坐席挂机后一直停在话后处理接不了新电话 */
    public void releaseAfterCall() {
        if (acwSeconds <= 0) {
            return;
        }
        long deadline = System.currentTimeMillis() - acwSeconds * 1000L;
        afterCallSince.forEach((seatId, since) -> {
            if (since > deadline) {
                return;
            }
            try {
                CallSeatDO seat = TenantManager.withoutTenantCondition(() -> callSeatDao.getById(seatId));
                if (seat != null && seat.getStatus() == SeatStatusEnum.AFTER_CALL) {
                    Integer from = seat.getStatus().getValue();
                    seat.setStatus(SeatStatusEnum.IDLE);
                    TenantManager.withoutTenantCondition(() -> callSeatDao.updateById(seat));
                    seatStateLogRecorder.record(seat, from);
                    // 话后处理结束，重新接队列来电
                    seatQueueAvailability.sync(seat);
                    busySince.remove(seatId);
                    log.info("[SeatStatus] 坐席 {}（分机 {}）话后处理超时，自动恢复空闲", seat.getSeatNo(), seat.getExtension());
                }
                afterCallSince.remove(seatId);
            } catch (Exception exception) {
                // 单条回收失败留到下一轮，不清标记
                log.warn("[SeatStatus] 回收坐席 {} 话后处理失败: {}", seatId, exception.getMessage());
            }
        });
    }

    /**
     * 启动对账：库里停在"话后处理"的坐席直接回空闲。
     * 重启后没有任何"正在话后处理"的上下文，不回的话这些坐席会永远卡住。
     */
    @EventListener(ApplicationReadyEvent.class)
    public void resetAfterCallOnStartup() {
        try {
            // 重启前遗留的 BUSY：无从判断是否真在通话，从启动时刻起算超时窗口；
            // 快照正常时下一轮扫描会被真实通道确认，不会误放
            List<CallSeatDO> busySeats = TenantManager.withoutTenantCondition(() -> callSeatDao.list(
                    Wrappers.getQueryWrapper().eq(CallSeatDO::getStatus, SeatStatusEnum.BUSY.getValue())));
            if (busySeats != null) {
                for (CallSeatDO seat : busySeats) {
                    busySince.put(seat.getId(), System.currentTimeMillis());
                }
            }
            List<CallSeatDO> seats = TenantManager.withoutTenantCondition(() -> callSeatDao.list(
                    Wrappers.getQueryWrapper().eq(CallSeatDO::getStatus, SeatStatusEnum.AFTER_CALL.getValue())));
            if (seats == null || seats.isEmpty()) {
                return;
            }
            for (CallSeatDO seat : seats) {
                Integer from = seat.getStatus().getValue();
                seat.setStatus(SeatStatusEnum.IDLE);
                TenantManager.withoutTenantCondition(() -> callSeatDao.updateById(seat));
                seatStateLogRecorder.record(seat, from);
                seatQueueAvailability.sync(seat);
            }
            log.warn("[SeatStatus] 启动对账：{} 个坐席从话后处理恢复空闲", seats.size());
        } catch (Exception exception) {
            log.error("[SeatStatus] 启动回收话后处理状态失败", exception);
        }
    }

    /**
     * 通道名转端点名：{@code PJSIP/1001-0000000a → 1001}，
     * 非默认租户的端点带前缀（{@code t000001_1001}）也能原样解析出来。
     *
     * <p>包级可见，便于单元测试覆盖通道名截取规则；实现统一委托 {@link AsteriskChannelName}。</p>
     */
    String endpointOf(String channel) {
        // 端点名可能自带连字符（sim-carrier），必须按最后一个 '-' 截，否则会被截成 sim
        return AsteriskChannelName.endpointOf(channel);
    }

    private void markBusy(String endpoint, String channel) {
        if (Fc.isBlank(endpoint)) {
            return;
        }
        List<CallSeatDO> seats = seatsOf(endpoint);
        for (CallSeatDO seat : seats) {
            // 离线说明没签入，话机在打也不代表在岗；已经通话中的不重复写
            if (seat.getStatus() == SeatStatusEnum.OFFLINE || seat.getStatus() == SeatStatusEnum.BUSY) {
                continue;
            }
            Integer from = seat.getStatus() == null ? null : seat.getStatus().getValue();
            seat.setStatus(SeatStatusEnum.BUSY);
            TenantManager.withoutTenantCondition(() -> callSeatDao.updateById(seat));
            seatStateLogRecorder.record(seat, from);
            afterCallSince.remove(seat.getId());
            busySince.put(seat.getId(), System.currentTimeMillis());
            log.info("[SeatStatus] 坐席 {}（分机 {}）通话中==>>channel={}", seat.getSeatNo(), seat.getExtension(), channel);
        }
    }

    private void markAfterCall(String endpoint, String channel) {
        if (Fc.isBlank(endpoint)) {
            return;
        }
        List<CallSeatDO> seats = seatsOf(endpoint);
        for (CallSeatDO seat : seats) {
            if (seat.getStatus() != SeatStatusEnum.BUSY) {
                continue;
            }
            Integer from = seat.getStatus().getValue();
            seat.setStatus(SeatStatusEnum.AFTER_CALL);
            TenantManager.withoutTenantCondition(() -> callSeatDao.updateById(seat));
            seatStateLogRecorder.record(seat, from);
            afterCallSince.put(seat.getId(), System.currentTimeMillis());
            busySince.remove(seat.getId());
            // 话后处理期间暂停队列派单，否则客户会在坐席刚挂机时被立刻派进来
            seatQueueAvailability.sync(seat);
            log.info("[SeatStatus] 坐席 {}（分机 {}）进入话后处理==>>channel={}", seat.getSeatNo(), seat.getExtension(), channel);
        }
    }

    private List<CallSeatDO> seatsOf(String endpoint) {
        List<CallSeatDO> seats = TenantManager.withoutTenantCondition(() -> callSeatDao.list(
                Wrappers.getQueryWrapper().eq(CallSeatDO::getEndpointId, endpoint)));
        return seats == null ? List.of() : seats;
    }
}
