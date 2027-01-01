package com.itxinfei.callcenter.aster.service.support;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import com.mybatisflex.core.tenant.TenantManager;
import com.itxinfei.callcenter.aster.constants.CallRouteProcessEnum;
import com.itxinfei.callcenter.aster.constants.OutCallStatusEnum;
import com.itxinfei.callcenter.aster.constants.TaskStatusEnum;
import com.itxinfei.callcenter.aster.constants.VariableNameEnum;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.EndpointsDao;
import com.itxinfei.callcenter.aster.dbs.dao.ivr.CallRouteDao;
import com.itxinfei.callcenter.aster.dbs.dao.ivr.OutTaskCallDao;
import com.itxinfei.callcenter.aster.dbs.dao.ivr.OutTaskDao;
import com.itxinfei.callcenter.aster.dbs.dao.ivr.OutTaskLineDao;
import com.itxinfei.callcenter.aster.dbs.dao.outbound.mapper.OutboundStatsMapper;
import com.itxinfei.callcenter.aster.dbs.dao.trunk.CallTrunkDao;
import com.itxinfei.callcenter.aster.dbs.entity.asterisk.EndpointsDO;
import com.itxinfei.callcenter.aster.dbs.entity.ivr.CallRouteDO;
import com.itxinfei.callcenter.aster.dbs.entity.ivr.OutTaskCallDO;
import com.itxinfei.callcenter.aster.dbs.entity.ivr.OutTaskDO;
import com.itxinfei.callcenter.aster.dbs.entity.trunk.CallTrunkDO;
import com.itxinfei.callcenter.aster.constants.TrunkEndpoint;
import com.itxinfei.callcenter.aster.utils.PhoneMasker;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundPacingSampleVO;
import com.itxinfei.callcenter.aster.service.IProcessService;
import com.itxinfei.callcenter.aster.service.guard.GuardContext;
import com.itxinfei.callcenter.aster.service.guard.GuardDecision;
import com.itxinfei.callcenter.aster.service.guard.OutboundCallGuard;
import com.itxinfei.callcenter.aster.service.line.OutboundDialPlan;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.asteriskjava.manager.ManagerConnection;
import org.asteriskjava.manager.ManagerConnectionState;
import org.asteriskjava.manager.action.OriginateAction;
import org.asteriskjava.manager.response.ManagerResponse;
import org.redisson.api.RAtomicLong;
import org.redisson.api.RBucket;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.aster.internal.properties.AsteriskProperties;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantBroker;
import com.itxinfei.callcenter.platform.util.Fc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 外呼任务调度器。
 * <p>
 * 只做三件事：把到点的定时任务拉起、按并发数占用号码、通过 AMI {@code Originate} 把呼叫交给
 * Asterisk 的 {@code outbound-dialer -> robot -> call.agi?type=2} 链路。号码结果由
 * {@code OutboundTaskCallListener} 根据 AMI 事件回写。
 * <p>
 * 真正的拨号串默认是 {@code PJSIP/<号码>@<trunk_业务ID>}，由 {@link OutboundDialPlan} 生成；
 * 与底座 {@code OutAgiHandler} 的中继端点命名一致。CDR 中
 * {@code src=号码 / dst=robot / channel=PJSIP/<线路端点>} 的记录证明该链路可用。
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "itxinfei-callcenter.outbound", name = "enabled", havingValue = "true", matchIfMissing = true)
public class OutboundTaskScheduler {

    private static final String ACTION_ID_PREFIX = "itxinfei-callcenter-out-";
    private static final String PARAMS_KEY_PREFIX = "call:variable:";
    private static final String PACE_KEY_PREFIX = "itxinfei-callcenter:outbound:pace:";
    private static final String LOCK_KEY_PREFIX = "itxinfei-callcenter:outbound:task:";
    /** 线路轮换计数器：每个任务一个自增游标，对线路池大小取模取下一条线路。 */
    private static final String LINE_CURSOR_PREFIX = "itxinfei-callcenter:outbound:line:cursor:";
    private static final long WARN_INTERVAL_MS = 60_000L;
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    private final OutTaskDao outTaskDao;
    private final OutTaskCallDao outTaskCallDao;
    private final CallRouteDao callRouteDao;
    private final CallTrunkDao callTrunkDao;
    private final EndpointsDao endpointsDao;
    private final IProcessService processService;
    private final OutboundCallGuard outboundCallGuard;
    private final RecordNoticeResolver recordNoticeResolver;
    private final OutboundStatsMapper outboundStatsMapper;
    private final OutTaskLineDao outTaskLineDao;
    private final OutboundDialPlan outboundDialPlan;
    private final RedissonClient redissonClient;
    private final ObjectProvider<ManagerConnection> managerConnectionProvider;
    private final AsteriskProperties asteriskProperties;
    private final ObjectMapper objectMapper;

    private final Map<String, Long> lastWarn = new ConcurrentHashMap<>();

    /**
     * 「拨打中」超过多少分钟仍未回写，按异常结束释放并发位。默认 60 分钟，避免误伤正常长通话。
     */
    @Value("${itxinfei-callcenter.outbound.stale-minutes:60}")
    private long staleMinutes;

    /**
     * 所有号码处理完（没有待拨、拨打中、待重呼）后是否自动结束任务。
     */
    @Value("${itxinfei-callcenter.outbound.auto-finish:true}")
    private boolean autoFinish;

    /**
     * 预测拨号：开启后并发不再固定，按最近一段真实接通率与平均通话时长动态取值。
     * <p>默认关闭——先观察样本和效果，确认稳定后再逐任务打开。</p>
     */
    @Value("${itxinfei-callcenter.outbound.pacing.enabled:false}")
    private boolean pacingEnabled;

    /** 每路每小时期望触达的客户数，用于换算建议并发 */
    @Value("${itxinfei-callcenter.outbound.pacing.target-hourly-per-robot:30}")
    private int pacingTargetHourly;

    /** 允许降到的最低并发，避免接通率异常时几乎停摆 */
    @Value("${itxinfei-callcenter.outbound.pacing.min-concurrency:1}")
    private int pacingMinConcurrency;

    /** 统计样本上限，最近 N 条已出结果的外呼 */
    @Value("${itxinfei-callcenter.outbound.pacing.sample-limit:50}")
    private int pacingSampleLimit;

    /**
     * 占用回收是全局更新，不必每 5 秒扫一次，默认 60 秒一次。
     */
    private static final long STALE_SCAN_INTERVAL_MS = 60_000L;
    private long lastStaleScanAt;

    /**
     * 定时轮询。间隔默认 5 秒，首次延迟 20 秒，等 AMI 和数据库连接就绪。
     */
    @Scheduled(fixedDelayString = "${itxinfei-callcenter.outbound.fixed-delay-ms:5000}",
            initialDelayString = "${itxinfei-callcenter.outbound.initial-delay-ms:20000}")
    @SchedulerLock(name = "OutboundTaskScheduler#poll")
    public void poll() {
        try {
            recoverStaleCalls();
        } catch (Exception exception) {
            log.error("[OutboundScheduler] 回收异常占用失败", exception);
        }
        ManagerConnection connection = managerConnectionProvider.getIfAvailable();
        if (connection == null || connection.getState() != ManagerConnectionState.CONNECTED) {
            warn("ami", "AMI 未连接，外呼调度暂停");
            return;
        }
        try {
            activateTimedTasks();
        } catch (Exception exception) {
            log.error("[OutboundScheduler] 定时任务启动扫描失败", exception);
        }
        try {
            dispatchActiveTasks();
        } catch (Exception exception) {
            log.error("[OutboundScheduler] 外呼任务扫描失败", exception);
        }
    }

    /**
     * 回收长时间停留在「拨打中」的记录。AMI 断开时也执行，避免重启后旧占用一直卡着。
     */
    private void recoverStaleCalls() {
        if (staleMinutes <= 0) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastStaleScanAt < STALE_SCAN_INTERVAL_MS) {
            return;
        }
        lastStaleScanAt = now;
        LocalDateTime threshold = LocalDateTime.now(ZONE).minusMinutes(staleMinutes);
        int recovered = outTaskCallDao.recoverStalePlaying(threshold);
        if (recovered > 0) {
            log.warn("[OutboundScheduler] 回收异常占用, count={}, threshold={}", recovered, threshold);
        }
    }

    /**
     * 把开始日期已到、从未启动过、当前落在时间窗内的定时任务置为进行中。
     */
    private void activateTimedTasks() {
        LocalDateTime now = LocalDateTime.now(ZONE);
        var candidates = TenantManager.withoutTenantCondition(() -> outTaskDao.listTimedCandidates(now.toLocalDate()));
        for (OutTaskDO task : candidates) {
            if (!OutboundScheduleMatcher.canActivate(task, now)) {
                continue;
            }
            AtomicBoolean ready = new AtomicBoolean(false);
            TenantBroker.runAs(tenant(task), tenantCode -> ready.set(routeReady(task) && anyLineReady(task)));
            if (!ready.get()) {
                continue;
            }
            boolean callable = TenantManager.withoutTenantCondition(
                    () -> outTaskCallDao.nextCallable(task, now) != null);
            if (!callable) {
                continue;
            }
            if (outTaskDao.activateTimed(task.getId()) > 0) {
                log.info("[OutboundScheduler] 定时任务已启动, task={}, startDate={}",
                        task.getId(), task.getStartDate());
            }
        }
    }

    private void dispatchActiveTasks() {
        var tasks = TenantManager.withoutTenantCondition(outTaskDao::listDispatchable);
        for (OutTaskDO task : tasks) {
            try {
                TenantBroker.runAs(tenant(task), tenantCode -> dispatchTask(task));
            } catch (Exception exception) {
                log.error("[OutboundScheduler] 任务调度异常, task={}", task.getId(), exception);
            }
        }
    }

    private void dispatchTask(OutTaskDO task) {
        if (task.getStatus() != TaskStatusEnum.ENABLE) {
            return;
        }
        LocalDateTime now = LocalDateTime.now(ZONE);
        if (!OutboundScheduleMatcher.isDispatchable(task, now)) {
            return;
        }
        if (!routeReady(task)) {
            return;
        }
        RLock lock = redissonClient.getLock(LOCK_KEY_PREFIX + task.getId());
        boolean locked = false;
        try {
            //单轮调度时长不可控（并发数 × 号码处理 + AMI 交互），固定租约会在中途失效导致多实例并发重复发起。
            //改用看门狗自动续期：持有期间持续续租，任务结束（或进程崩溃后租约到期）才释放。
            locked = lock.tryLock(0, -1, TimeUnit.SECONDS);
            if (!locked) {
                return;
            }
            int robotNum = resolveRobotNum(task);
            int playing = outTaskCallDao.countPlaying(task.getId());
            int slots = robotNum - playing;
            if (slots <= 0) {
                return;
            }
            // 本轮线路池与并发快照：池里某条线路跑满就不再往它身上堆，
            // 本地扣减计数避免每选一条就查一次库
            List<OutboundLineSelector.LineOption> lineOptions = lineOptionsOf(task);
            Map<String, Integer> lineBusy = new HashMap<>();
            for (OutboundLineSelector.LineOption option : lineOptions) {
                lineBusy.put(option.lineId(), outTaskCallDao.countPlayingByLine(option.lineId()));
            }
            RAtomicLong lineCursor = redissonClient.getAtomicLong(LINE_CURSOR_PREFIX + task.getId());
            // 守卫拦截不消耗并发位，所以用 while：命中后标记并继续取下一个号码；
            // 普通发起和 CAS 失败（已被其他实例占用）都计入 dispatched，保持原有推进语义。
            int dispatched = 0;
            int intercepted = 0;
            while (dispatched < slots) {
                if (!acquirePace(task)) {
                    break;
                }
                OutTaskCallDO call = outTaskCallDao.nextCallable(task, LocalDateTime.now(ZONE));
                if (call == null) {
                    break;
                }
                // 发起前守卫（M3）：禁呼三层 → 禁呼时段 → 限流；命中不消耗并发位，标记后继续取下一个号码
                GuardDecision decision = outboundCallGuard.check(GuardContext.builder()
                        .scene(GuardContext.SCENE_PREDICTIVE)
                        .tenantCode(task.getTenantCode())
                        .phone(call.getPhone())
                        .taskId(task.getId())
                        .operator(task.getCreateUser())
                        .build());
                if (!decision.isAllowed()) {
                    if (!outTaskCallDao.markIntercepted(call.getId(), decision.getRuleType().getValue())) {
                        // 记录状态已变化（被占用或已回写），原地重取会拿到同一条，直接退出本轮
                        break;
                    }
                    intercepted++;
                    // 号码脱敏后再入日志，口径同 CDR 导出（PhoneMasker）；轮末另有汇总计数
                    log.info("[OutboundScheduler] 守卫拦截，跳过, task={}, call={}, phone={}, rule={}/{}",
                            task.getId(), call.getId(), PhoneMasker.mask(call.getPhone()),
                            decision.getRuleType().getValue(), decision.getRuleLevel());
                    continue;
                }
                String lineId = pickLine(task, lineOptions, lineBusy, lineCursor.getAndIncrement());
                if (Fc.isBlank(lineId)) {
                    // 线路池全部满载：本号码先不发起，下一轮调度再试，避免堆在一条线上
                    break;
                }
                int previous = Fc.toInt(call.getStatus(), OutCallStatusEnum.UN_PLAYING.getValue());
                if (!outTaskCallDao.markPlaying(call.getId(), lineId)) {
                    dispatched++;
                    continue;
                }
                dispatched++;
                if (!lineReady(task.getId(), lineId)) {
                    // 线路刚被停用或端点未下发：释放本次占用并暂停本轮，下一轮调度重新取线
                    outTaskCallDao.restoreStatus(call.getId(), previous);
                    log.warn("[OutboundScheduler] 外呼线路不可用，暂停本轮, task={}, line={}", task.getId(), lineId);
                    break;
                }
                String paramsId = UUID.randomUUID().toString().replace("-", "");
                Map<String, Object> params;
                try {
                    params = parseParams(call.getCallParams());
                    putParams(paramsId, params);
                    sendOriginate(task, call, paramsId, previous, lineId);
                } catch (Exception exception) {
                    deleteParams(paramsId);
                    outTaskCallDao.restoreStatus(call.getId(), previous);
                    log.error("[OutboundScheduler] 外呼发起失败, task={}, call={}, phone={}",
                            task.getId(), call.getId(), PhoneMasker.mask(call.getPhone()), exception);
                    break;
                }
            }
            if (intercepted > 0) {
                log.info("[OutboundScheduler] 本轮守卫拦截 {} 个号码, task={}", intercepted, task.getId());
            }
            // 号码全部处理完（含重呼候选）后收尾，避免任务永远停在“进行中”
            if (autoFinish && !outTaskCallDao.hasPendingWork(task)) {
                if (outTaskDao.finishRunning(task.getId()) > 0) {
                    log.info("[OutboundScheduler] 任务已自动结束, task={}", task.getId());
                }
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        } catch (Exception exception) {
            log.error("[OutboundScheduler] 任务调度失败, task={}", task.getId(), exception);
        } finally {
            if (locked && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    /**
     * 同一任务两次外呼之间的最小间隔。用 Redis 记录，多实例部署时也生效。
     */
    private boolean acquirePace(OutTaskDO task) {
        int restSeconds = Fc.toInt(task.getRestSeconds(), 0);
        if (restSeconds <= 0) {
            return true;
        }
        RBucket<Long> bucket = redissonClient.getBucket(PACE_KEY_PREFIX + task.getId());
        long now = System.currentTimeMillis();
        Long last = bucket.get();
        if (last != null && now - last < restSeconds * 1000L) {
            return false;
        }
        bucket.set(now, restSeconds, TimeUnit.SECONDS);
        return true;
    }

    private Map<String, Object> parseParams(String json) {
        if (Fc.isBlank(json)) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {
            });
        } catch (Exception exception) {
            throw new IllegalArgumentException("号码携带的外呼参数不是合法 JSON", exception);
        }
    }

    private void putParams(String paramsId, Map<String, Object> params) {
        RBucket<Map<String, Object>> bucket = redissonClient.getBucket(PARAMS_KEY_PREFIX + paramsId);
        // getAndDelete 在 AGI 启动时消费；10 分钟足够覆盖拨号、振铃和接听，失败后也会主动删除
        bucket.set(params, 10, TimeUnit.MINUTES);
    }

    private void deleteParams(String paramsId) {
        try {
            redissonClient.getBucket(PARAMS_KEY_PREFIX + paramsId).delete();
        } catch (Exception exception) {
            log.warn("[OutboundScheduler] 清理外呼参数失败, key={}", paramsId, exception);
        }
    }

    /**
     * 发起呼叫。这里不设置 Application，而是把呼叫交给 {@code outbound-dialer} 的 {@code robot} 扩展，
     * 由 dialplan 执行 {@code call.agi?type=2}，与 SmartCall 现有 CDR 链路保持一致。
     */
    private void sendOriginate(OutTaskDO task, OutTaskCallDO call, String paramsId, int previous, String lineId) throws Exception {
        EndpointsDO endpoint = endpointsDao.getById(lineId);
        if (endpoint == null) {
            throw new IllegalStateException("外呼线路端点不存在: " + lineId);
        }
        String dialPhone = Fc.toStr(endpoint.getPrefix(), "") + call.getPhone();
        if (processService.isPhoneZero(call.getPhone(), endpoint)) {
            dialPhone = "0" + dialPhone;
        }
        int waitSeconds = Math.max(1, Fc.toInt(endpoint.getWaitAnswerSeconds(), 60));

        String contextOut = asteriskProperties.getContext() == null
                ? "outbound-dialer" : Fc.toStr(asteriskProperties.getContext().getOut(), "outbound-dialer");
        String exten = asteriskProperties.getContext() == null
                ? "robot" : Fc.toStr(asteriskProperties.getContext().getExten(), "robot");

        OriginateAction action = new OriginateAction();
        action.setActionId(ACTION_ID_PREFIX + call.getId() + "-" + previous);
        action.setChannel(outboundDialPlan.buildRobotChannel(call.getId(), lineId, dialPhone, waitSeconds));
        action.setContext(contextOut);
        action.setExten(exten);
        action.setPriority(1);
        // 主叫显示线路号码，不是客户号码。线路端点没配 callerid 时保持为空，
        // 交给运营商的 From 策略，绝不把被叫手机号当成主叫送出去。
        action.setCallerId(Fc.isBlank(endpoint.getCallerid()) ? null : endpoint.getCallerid().trim());
        action.setTimeout((long) waitSeconds * 1000L);
        action.setAsync(Boolean.TRUE);
        action.setAccount(ACTION_ID_PREFIX + call.getId());

        Map<String, String> variables = new HashMap<>();
        variables.put(VariableNameEnum.ROUTE_ID.getName(), String.valueOf(task.getAgentRouteId()));
        variables.put(VariableNameEnum.PARAMS.getName(), paramsId);
        // 线路标识用本次实际选中的线路，不是任务配置值：多线任务选哪条就该记哪条，
        // 话单 channel_line 与日终计费都按它归属（见 CallRecordRecorder#channelLine）
        variables.put(VariableNameEnum.LINE_ID.getName(), lineId);
        variables.put("itxinfeiTaskId", String.valueOf(task.getId()));
        variables.put("itxinfeiTaskCallId", String.valueOf(call.getId()));
        // 被叫号码：机器人外呼走 Local 通道，AGI 在发起腿上拿不到被叫，靠这个变量写话单
        variables.put(VariableNameEnum.DIAL_PHONE.getName(), dialPhone);
        // 合规告知音：机器人外呼与人工外呼同一口径，空串表示不播（租户关闭或未指定文件）
        variables.put("NOTICE_FILE", recordNoticeResolver.resolveNoticeFile(task.getTenantCode()));
        action.setVariables(variables);

        ManagerConnection connection = managerConnectionProvider.getIfAvailable();
        if (connection == null) {
            throw new IllegalStateException("AMI 连接未就绪");
        }
        ManagerResponse response = connection.sendAction(action);
        if (response != null && !"Success".equalsIgnoreCase(response.getResponse())) {
            throw new IllegalStateException("Originate 被 Asterisk 拒绝: " + response.getMessage());
        }
        log.info("[OutboundScheduler] Originate 已下发, task={}, call={}, phone={}, line={}, actionId={}",
                task.getId(), call.getId(), PhoneMasker.mask(call.getPhone()), lineId, action.getActionId());
    }

    /**
     * 任务当前应使用的机器人并发：预测拨号关闭时沿用任务上配置的固定并发；
     * 开启后按最近样本的接通率与平均通话时长换算建议值，异常时回落固定并发。
     */
    private int resolveRobotNum(OutTaskDO task) {
        int configured = Math.max(1, Fc.toInt(task.getRobotNum(), 1));
        if (!pacingEnabled(task)) {
            return configured;
        }
        try {
            OutboundPacingSampleVO sample = outboundStatsMapper.pacingSample(task.getId(), pacingSampleLimit);
            double rate = sample == null || sample.getAnswerRate() == null ? Double.NaN : sample.getAnswerRate();
            Integer talk = sample == null ? null : sample.getAvgTalkSeconds();
            int size = sample == null || sample.getSampleSize() == null ? 0 : sample.getSampleSize();
            int planned = PacingPlanner.plan(configured, pacingTargetHourly, rate, talk,
                    Fc.toInt(task.getRestSeconds(), 0), size, pacingMinConcurrency);
            log.debug("[OutboundScheduler] 预测并发, task={}, 固定并发={}, 建议={}", task.getId(), configured, planned);
            return planned;
        } catch (Exception exception) {
            log.warn("[OutboundScheduler] 预测并发计算失败，回落固定并发, task={}", task.getId(), exception);
            return configured;
        }
    }

    /**
     * 预测拨号是否对本任务生效：任务上显式配了开关就按任务来，没配（null）才回落全局配置。
     * <p>抽成静态纯函数是为了能直接单测，不必起 Spring 上下文。</p>
     */
    static boolean pacingEnabled(OutTaskDO task, boolean globalEnabled) {
        return task.getPacingEnabled() != null ? Boolean.TRUE.equals(task.getPacingEnabled()) : globalEnabled;
    }

    private boolean pacingEnabled(OutTaskDO task) {
        return pacingEnabled(task, pacingEnabled);
    }

    /**
     * 从任务的线路池里选一条还有并发余量的线路：Redis 游标决定起点，
     * {@link OutboundLineSelector} 负责跳过满载线路并在本地快照上扣减。
     * 池为空（历史任务未回填）时回落首选线路；池内全满返回 null。
     */
    private String pickLine(OutTaskDO task, List<OutboundLineSelector.LineOption> options,
                            Map<String, Integer> busy, long cursor) {
        if (options.isEmpty()) {
            return task.getLineId();
        }
        int index = OutboundLineSelector.choose(options, busy, cursor);
        return index < 0 ? null : options.get(index).lineId();
    }

    /**
     * 任务的线路池选项（含各自并发上限）；未回填线路池的历史任务返回空列表。
     */
    private List<OutboundLineSelector.LineOption> lineOptionsOf(OutTaskDO task) {
        List<String> lines = outTaskLineDao.listLineIds(task.getId());
        if (lines.isEmpty()) {
            return List.of();
        }
        Map<String, Integer> limits = outTaskLineDao.mapMaxConcurrent(List.of(task.getId()))
                .getOrDefault(task.getId(), Map.of());
        return lines.stream()
                .map(line -> new OutboundLineSelector.LineOption(line, limits.get(line)))
                .toList();
    }

    /**
     * 单条外呼线路在发起时刻是否仍然可用：运行中允许停用线路，因此每次发起前重新校验。
     */
    private boolean lineReady(Long taskId, String lineId) {
        Long trunkId = trunkId(lineId);
        if (trunkId == null) {
            warn("line-" + taskId, "外呼线路标识不正确, task=" + taskId + ", line=" + lineId);
            return false;
        }
        CallTrunkDO trunk = callTrunkDao.getById(trunkId);
        if (trunk == null || !Boolean.TRUE.equals(trunk.getEnabled())
                || trunk.getTrunkType() == null || !trunk.getTrunkType().canOutbound()) {
            warn("trunk-" + taskId, "外呼线路不可用, task=" + taskId);
            return false;
        }
        EndpointsDO endpoint = endpointsDao.getById(lineId);
        if (endpoint == null) {
            warn("endpoint-" + taskId, "中继端点未下发, task=" + taskId + ", endpoint=" + lineId);
            return false;
        }
        return true;
    }

    /**
     * 定时拉起前判断：模板可用且线路池里至少有一条线路可用；全不可用时本轮不激活，等下一轮重试。
     */
    private boolean anyLineReady(OutTaskDO task) {
        List<String> lines = outTaskLineDao.listLineIds(task.getId());
        if (lines.isEmpty()) {
            lines = List.of(task.getLineId());
        }
        for (String line : lines) {
            if (lineReady(task.getId(), line)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 呼出模板（路由）是否仍然可用。运行中允许停用模板，因此每轮都重新校验。
     */
    private boolean routeReady(OutTaskDO task) {
        CallRouteDO route = callRouteDao.getById(task.getAgentRouteId());
        if (route == null
                || route.getProcess() == null
                || route.getProcess() != CallRouteProcessEnum.OUTEND.getValue()
                || !Boolean.TRUE.equals(route.getStatus())) {
            warn("route-" + task.getId(), "呼出模板不可用, task=" + task.getId());
            return false;
        }
        return true;
    }

    private Long trunkId(String lineId) {
        return TrunkEndpoint.parse(lineId);
    }

    private String tenant(OutTaskDO task) {
        return Fc.isBlank(task.getTenantCode()) ? "000000" : task.getTenantCode();
    }

    private void warn(String key, String message) {
        long now = System.currentTimeMillis();
        Long last = lastWarn.get(key);
        if (last == null || now - last >= WARN_INTERVAL_MS) {
            lastWarn.put(key, now);
            log.warn("[OutboundScheduler] {}", message);
        }
    }
}
