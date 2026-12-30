package com.itxinfei.callcenter.aster.service.support;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.mybatisflex.core.tenant.TenantManager;
import com.itxinfei.callcenter.aster.constants.CallRouteProcessEnum;
import com.itxinfei.callcenter.aster.constants.InterceptRuleEnum;
import com.itxinfei.callcenter.aster.constants.OutCallStatusEnum;
import com.itxinfei.callcenter.aster.constants.TaskStatusEnum;
import com.itxinfei.callcenter.aster.constants.TrunkEndpoint;
import com.itxinfei.callcenter.aster.constants.TrunkTypeEnum;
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
import com.itxinfei.callcenter.aster.internal.properties.AsteriskProperties;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundPacingSampleVO;
import com.itxinfei.callcenter.aster.service.IProcessService;
import com.itxinfei.callcenter.aster.service.guard.GuardDecision;
import com.itxinfei.callcenter.aster.service.guard.OutboundCallGuard;
import com.itxinfei.callcenter.aster.service.line.PjsipOutboundDialPlan;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.asteriskjava.manager.ManagerConnection;
import org.asteriskjava.manager.action.OriginateAction;
import org.asteriskjava.manager.response.ManagerResponse;
import org.redisson.api.RAtomicLong;
import org.redisson.api.RBucket;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 外呼调度器分支覆盖：并发换算、模板/线路可用性、线路选择、拨打间隔，以及 {@code dispatchTask}
 * 的主干分支（状态门禁、并发槽位、DNC 跳过、CAS 失败、线路回滚、自动收尾）。
 *
 * <p>调度入口 {@code poll()} 会先走 mybatis-flex 的 {@code TenantManager} 静态调用，单测不起
 * Spring 上下文拿不到租户处理器，因此这里直接打 {@code dispatchTask}（包内私有方法），
 * 它本身不依赖租户静态 API，是这条链路真正做决策的地方。</p>
 */
@ExtendWith(MockitoExtension.class)
class OutboundTaskSchedulerTest {

    @Mock
    private OutTaskDao outTaskDao;
    @Mock
    private OutTaskCallDao outTaskCallDao;
    @Mock
    private CallRouteDao callRouteDao;
    @Mock
    private CallTrunkDao callTrunkDao;
    @Mock
    private EndpointsDao endpointsDao;
    @Mock
    private IProcessService processService;
    @Mock
    private OutboundCallGuard outboundCallGuard;
    @Mock
    private RecordNoticeResolver recordNoticeResolver;
    @Mock
    private OutboundStatsMapper outboundStatsMapper;
    @Mock
    private OutTaskLineDao outTaskLineDao;
    @Mock
    private RedissonClient redissonClient;
    @Mock
    private ObjectProvider<ManagerConnection> managerConnectionProvider;
    @Mock
    private ManagerConnection managerConnection;
    @Mock
    private RLock lock;
    @Mock
    private RAtomicLong lineCursor;
    @Mock
    private RBucket<Object> bucket;

    private OutboundTaskScheduler scheduler;

    @BeforeEach
    void setUp() {
        scheduler = new OutboundTaskScheduler(outTaskDao, outTaskCallDao, callRouteDao, callTrunkDao,
                endpointsDao, processService, outboundCallGuard, recordNoticeResolver,
                outboundStatsMapper, outTaskLineDao, new PjsipOutboundDialPlan(), redissonClient,
                managerConnectionProvider, new AsteriskProperties(), JsonMapper.builder().build());
        ReflectionTestUtils.setField(scheduler, "staleMinutes", 60L);
        ReflectionTestUtils.setField(scheduler, "autoFinish", true);
        ReflectionTestUtils.setField(scheduler, "pacingEnabled", false);
        ReflectionTestUtils.setField(scheduler, "pacingTargetHourly", 30);
        ReflectionTestUtils.setField(scheduler, "pacingMinConcurrency", 1);
        ReflectionTestUtils.setField(scheduler, "pacingSampleLimit", 50);
        lenient().when(redissonClient.getLock(anyString())).thenReturn(lock);
        lenient().when(redissonClient.getAtomicLong(anyString())).thenReturn(lineCursor);
        lenient().when(redissonClient.getBucket(anyString())).thenReturn(bucket);
        lenient().when(managerConnectionProvider.getIfAvailable()).thenReturn(managerConnection);
        // 调度链路每个号码都会先过守卫；默认放行，各用例按需覆盖成拦截
        lenient().when(outboundCallGuard.check(any())).thenReturn(GuardDecision.allow());
        // 告知音默认不播（未配租户设置），需要断言通道变量的用例单独覆盖
        lenient().when(recordNoticeResolver.resolveNoticeFile(anyString())).thenReturn("");
        // finally 里用 isHeldByCurrentThread 兜底，mock 默认 false 会让 unlock 永远不执行
        lenient().when(lock.isHeldByCurrentThread()).thenReturn(true);
    }

    // ---------------- 并发换算 ----------------

    @Test
    void pacingOffUsesConfiguredConcurrencyWithLowerBound() {
        assertEquals(3, resolveRobotNum(task().setRobotNum(3).setPacingEnabled(false)));
        // 配 0 或负数都按 1 处理，不能让任务永远起不来
        assertEquals(1, resolveRobotNum(task().setRobotNum(0)));
        assertEquals(1, resolveRobotNum(task().setRobotNum(-2)));
    }

    @Test
    void pacingOnFallsBackWhenSampleMissingOrCalculationFails() {
        ReflectionTestUtils.setField(scheduler, "pacingEnabled", true);
        OutTaskDO task = task().setRobotNum(4).setRestSeconds(0);

        when(outboundStatsMapper.pacingSample(eq(1L), anyInt())).thenReturn(null);
        assertEquals(4, resolveRobotNum(task));

        when(outboundStatsMapper.pacingSample(eq(1L), anyInt()))
                .thenThrow(new IllegalStateException("redis down"));
        assertEquals(4, resolveRobotNum(task));
    }

    @Test
    void pacingOnUsesPlannerResultFromSample() {
        ReflectionTestUtils.setField(scheduler, "pacingEnabled", true);
        OutTaskDO task = task().setRobotNum(8).setRestSeconds(0);
        OutboundPacingSampleVO sample = new OutboundPacingSampleVO();
        sample.setAnswerRate(0.5d);
        sample.setAvgTalkSeconds(60);
        sample.setSampleSize(50);
        when(outboundStatsMapper.pacingSample(eq(1L), anyInt())).thenReturn(sample);

        int planned = resolveRobotNum(task);
        assertTrue(planned >= 1, "预测并发不能低于下限");
    }

    // ---------------- 模板与线路可用性 ----------------

    @Test
    void routeReadyRejectsMissingWrongProcessAndDisabledRoute() {
        when(callRouteDao.getById(7L)).thenReturn(null);
        assertEquals(Boolean.FALSE, call(Boolean.class, "routeReady", task()));

        when(callRouteDao.getById(7L)).thenReturn(route(CallRouteProcessEnum.INTEND.getValue(), true));
        assertEquals(Boolean.FALSE, call(Boolean.class, "routeReady", task()), "非呼出模板不能发起外呼");

        when(callRouteDao.getById(7L)).thenReturn(route(CallRouteProcessEnum.OUTEND.getValue(), false));
        assertEquals(Boolean.FALSE, call(Boolean.class, "routeReady", task()), "停用模板不能发起外呼");

        when(callRouteDao.getById(7L)).thenReturn(route(CallRouteProcessEnum.OUTEND.getValue(), true));
        assertEquals(Boolean.TRUE, call(Boolean.class, "routeReady", task()));
    }

    @Test
    void lineReadyRejectsBadEndpointDisabledTrunkNonOutboundTypeAndMissingEndpoint() {
        // 端点标识不是 trunk_xxx，解析不出中继ID
        assertEquals(Boolean.FALSE, call(Boolean.class, "lineReady", 1L, "PJSIP/1001"));

        when(callTrunkDao.getById(1L)).thenReturn(trunk(TrunkTypeEnum.OUTBOUND, false));
        assertEquals(Boolean.FALSE, call(Boolean.class, "lineReady", 1L, TrunkEndpoint.of(1L)), "停用中继不能发起");

        when(callTrunkDao.getById(1L)).thenReturn(trunk(TrunkTypeEnum.INBOUND, true));
        assertEquals(Boolean.FALSE, call(Boolean.class, "lineReady", 1L, TrunkEndpoint.of(1L)), "纯呼入中继不能发起");

        when(callTrunkDao.getById(1L)).thenReturn(trunk(TrunkTypeEnum.OUTBOUND, true));
        when(endpointsDao.getById(TrunkEndpoint.of(1L))).thenReturn(null);
        assertEquals(Boolean.FALSE, call(Boolean.class, "lineReady", 1L, TrunkEndpoint.of(1L)), "端点未下发不能发起");

        when(endpointsDao.getById(TrunkEndpoint.of(1L))).thenReturn(new EndpointsDO());
        assertEquals(Boolean.TRUE, call(Boolean.class, "lineReady", 1L, TrunkEndpoint.of(1L)));
    }

    // ---------------- 线路选择与拨打间隔 ----------------

    @Test
    void pickLineFallsBackToPreferredLineWhenPoolEmpty() {
        OutTaskDO task = task().setLineId("trunk_9");
        assertEquals("trunk_9", call(String.class, "pickLine", task, List.of(), Map.of(), 0L));
    }

    @Test
    void acquirePaceSkipsRedisWhenRestSecondsNotPositive() {
        assertEquals(Boolean.TRUE, call(Boolean.class, "acquirePace", task().setRestSeconds(0)));
        assertEquals(Boolean.TRUE, call(Boolean.class, "acquirePace", task().setRestSeconds(null)));
        verify(redissonClient, never()).getBucket(anyString());
    }

    @Test
    void acquirePaceBlocksWithinIntervalAndRefreshesAfter() {
        OutTaskDO task = task().setRestSeconds(30);
        long now = System.currentTimeMillis();
        when(bucket.get()).thenReturn(now - 1000L);
        assertEquals(Boolean.FALSE, call(Boolean.class, "acquirePace", task), "间隔未到必须挡住");

        when(bucket.get()).thenReturn(now - 31_000L);
        assertEquals(Boolean.TRUE, call(Boolean.class, "acquirePace", task), "超过间隔放行并刷新时间");
        verify(bucket).set(anyLong(), eq(30L), any());
    }

    // ---------------- dispatchTask 主干 ----------------

    @Test
    void dispatchSkipsWhenTaskIsNotRunning() {
        dispatch(task().setStatus(TaskStatusEnum.DISABLE));

        verifyNoInteractions(lock);
        verify(outTaskCallDao, never()).nextCallable(any(), any());
    }

    @Test
    void dispatchSkipsOutsideAllowedTimeWindow() {
        dispatch(task().setTimes(List.of("01:00~02:00")));

        verifyNoInteractions(lock);
        verify(outTaskCallDao, never()).nextCallable(any(), any());
    }

    @Test
    void dispatchSkipsWhenRouteNotReady() {
        when(callRouteDao.getById(7L)).thenReturn(null);

        dispatch(task());

        verifyNoInteractions(lock);
        verify(outTaskCallDao, never()).nextCallable(any(), any());
    }

    @Test
    void dispatchSkipsWhenLockNotAcquired() throws Exception {
        // 先铺公共条件，再用最后一条 stub 覆盖锁结果，避免被 readyForDispatch 反向盖掉
        readyRouteAndLines();
        when(lock.tryLock(0, -1, java.util.concurrent.TimeUnit.SECONDS)).thenReturn(false);

        dispatch(task());

        verify(lock, never()).unlock();
        verify(outTaskCallDao, never()).nextCallable(any(), any());
    }

    @Test
    void dispatchDoesNothingWhenConcurrencySlotsExhausted() throws Exception {
        when(lock.tryLock(0, -1, java.util.concurrent.TimeUnit.SECONDS)).thenReturn(true);
        readyRouteAndLines();
        when(outTaskCallDao.countPlaying(1L)).thenReturn(5);

        dispatch(task().setRobotNum(5));

        verify(outTaskCallDao, never()).nextCallable(any(), any());
        verify(lock).unlock();
    }

    @Test
    void dispatchOriginatesWithExpectedChannelAndVariables() throws Exception {
        when(lock.tryLock(0, -1, java.util.concurrent.TimeUnit.SECONDS)).thenReturn(true);
        readyRouteAndLines();
        when(outTaskCallDao.countPlaying(1L)).thenReturn(0);
        when(outTaskCallDao.nextCallable(any(), any())).thenReturn(call("13800138000"));
        when(outTaskCallDao.markPlaying(eq(10L), anyString())).thenReturn(true);
        when(endpointsDao.getById("trunk_1")).thenReturn(endpoint());
        when(managerConnection.sendAction(any(OriginateAction.class)))
                .thenReturn(response("Success"));
        when(outTaskCallDao.hasPendingWork(any())).thenReturn(false);

        dispatch(task());

        ArgumentCaptor<OriginateAction> captor = ArgumentCaptor.forClass(OriginateAction.class);
        verify(managerConnection).sendAction(captor.capture());
        OriginateAction action = captor.getValue();
        // 机器人外呼的被叫腿包 Local：拨号计划拿 DIALSTATUS 换算挂机原因，后台才能写回 忙/空号/未应答
        assertEquals("Local/dial-10-60-trunk_1-13800138000@outbound-robot-dial", action.getChannel());
        assertEquals("outbound-dialer", action.getContext());
        assertEquals("robot", action.getExten());
        assertEquals("02258560001", action.getCallerId(), "主叫必须是线路号码，绝不能是被叫手机号");
        assertEquals("itxinfei-callcenter-out-10-0", action.getActionId());
        assertEquals(Boolean.TRUE, action.getAsync());
        assertEquals("7", action.getVariables().get("routeId"));
        assertEquals("trunk_1", action.getVariables().get("lineId"));
        // 参数桶写入后由 AGI 消费，这里只确认确实写了
        verify(bucket).set(any(), eq(10L), any());
        // 号码处理完且开了自动收尾，任务应被置为结束
        verify(outTaskDao).finishRunning(1L);
    }

    @Test
    void dispatchSkipsInterceptedNumberWithoutConsumingSlot() throws Exception {
        when(lock.tryLock(0, -1, java.util.concurrent.TimeUnit.SECONDS)).thenReturn(true);
        readyRouteAndLines();
        when(outTaskCallDao.countPlaying(1L)).thenReturn(0);
        when(outTaskCallDao.nextCallable(any(), any())).thenReturn(call("13900139000"));
        when(outboundCallGuard.check(any())).thenReturn(
                GuardDecision.block(InterceptRuleEnum.DNC, "TENANT", "命中租户禁呼名单"));
        when(outTaskCallDao.markIntercepted(10L, "DNC")).thenReturn(true);
        when(outTaskCallDao.nextCallable(any(), any())).thenReturn(call("13900139000"), null);
        when(outTaskCallDao.hasPendingWork(any())).thenReturn(false);

        dispatch(task());

        verify(outTaskCallDao).markIntercepted(10L, "DNC");
        verify(outTaskCallDao, never()).markPlaying(anyLong(), anyString());
        verify(managerConnection, never()).sendAction(any());
        verify(outTaskDao).finishRunning(1L);
    }

    @Test
    void dispatchCountsCasFailureAsDispatchedWithoutOriginate() throws Exception {
        when(lock.tryLock(0, -1, java.util.concurrent.TimeUnit.SECONDS)).thenReturn(true);
        readyRouteAndLines();
        when(outTaskCallDao.countPlaying(1L)).thenReturn(0);
        when(outTaskCallDao.nextCallable(any(), any())).thenReturn(call("13800138000"), null);
        when(outTaskCallDao.markPlaying(eq(10L), anyString())).thenReturn(false);
        when(outTaskCallDao.hasPendingWork(any())).thenReturn(true);

        dispatch(task());

        verify(managerConnection, never()).sendAction(any());
        // 占用已被别的实例抢走时仍算推进过，避免这一轮反复取到同一条
        verify(outTaskCallDao, times(1)).nextCallable(any(), any());
    }

    @Test
    void dispatchStopsWhenAllLinesAreBusy() throws Exception {
        when(lock.tryLock(0, -1, java.util.concurrent.TimeUnit.SECONDS)).thenReturn(true);
        readyRouteAndLines();
        when(outTaskCallDao.countPlaying(1L)).thenReturn(0);
        when(outTaskLineDao.listLineIds(1L)).thenReturn(List.of("trunk_1"));
        when(outTaskLineDao.mapMaxConcurrent(List.of(1L))).thenReturn(Map.of(1L, Map.of("trunk_1", 2)));
        when(outTaskCallDao.countPlayingByLine("trunk_1")).thenReturn(2);
        when(outTaskCallDao.nextCallable(any(), any())).thenReturn(call("13800138000"));

        dispatch(task());

        verify(managerConnection, never()).sendAction(any());
    }

    @Test
    void dispatchRestoresStatusWhenLineBecomesUnavailable() throws Exception {
        when(lock.tryLock(0, -1, java.util.concurrent.TimeUnit.SECONDS)).thenReturn(true);
        readyRouteAndLines();
        when(outTaskCallDao.countPlaying(1L)).thenReturn(0);
        when(outTaskCallDao.nextCallable(any(), any())).thenReturn(call("13800138000"));
        when(outTaskCallDao.markPlaying(eq(10L), anyString())).thenReturn(true);
        // 发起前校验发现线路已停用：lineReady 只查一次，直接给不可用态
        when(callTrunkDao.getById(1L)).thenReturn(trunk(TrunkTypeEnum.OUTBOUND, false));

        dispatch(task());

        verify(outTaskCallDao).restoreStatus(10L, OutCallStatusEnum.UN_PLAYING.getValue());
        verify(managerConnection, never()).sendAction(any());
    }

    @Test
    void dispatchRestoresStatusAndClearsParamsWhenOriginateRejected() throws Exception {
        when(lock.tryLock(0, -1, java.util.concurrent.TimeUnit.SECONDS)).thenReturn(true);
        readyRouteAndLines();
        when(outTaskCallDao.countPlaying(1L)).thenReturn(0);
        when(outTaskCallDao.nextCallable(any(), any())).thenReturn(call("13800138000"));
        when(outTaskCallDao.markPlaying(eq(10L), anyString())).thenReturn(true);
        when(endpointsDao.getById("trunk_1")).thenReturn(endpoint());
        when(managerConnection.sendAction(any(OriginateAction.class))).thenReturn(response("Failure"));
        when(outTaskCallDao.hasPendingWork(any())).thenReturn(false);

        dispatch(task());

        verify(outTaskCallDao).restoreStatus(10L, OutCallStatusEnum.UN_PLAYING.getValue());
        verify(bucket).delete();
    }

    @Test
    void dispatchKeepsTaskRunningWhenPendingWorkRemains() throws Exception {
        when(lock.tryLock(0, -1, java.util.concurrent.TimeUnit.SECONDS)).thenReturn(true);
        readyRouteAndLines();
        when(outTaskCallDao.countPlaying(1L)).thenReturn(0);
        when(outTaskCallDao.nextCallable(any(), any())).thenReturn(null);
        when(outTaskCallDao.hasPendingWork(any())).thenReturn(true);

        dispatch(task());

        verify(outTaskDao, never()).finishRunning(anyLong());
    }

    // ---------------- 构造辅助 ----------------

    /**
     * 让 dispatchTask 走到「取号码」之前的公共条件全部就绪：锁可拿、模板可用、首选线路可用。
     */
    private void readyForDispatch() throws Exception {
        when(lock.tryLock(0, -1, java.util.concurrent.TimeUnit.SECONDS)).thenReturn(true);
        readyRouteAndLines();
    }

    private void readyRouteAndLines() {
        when(callRouteDao.getById(7L)).thenReturn(route(CallRouteProcessEnum.OUTEND.getValue(), true));
        // 只在走到 lineReady 的用例才会用到，未走到的用例由 lenient 放行
        lenient().when(callTrunkDao.getById(1L)).thenReturn(trunk(TrunkTypeEnum.OUTBOUND, true));
        lenient().when(endpointsDao.getById("trunk_1")).thenReturn(endpoint());
        lenient().when(processService.isPhoneZero(anyString(), any())).thenReturn(false);
    }

    private void dispatch(OutTaskDO task) {
        ReflectionTestUtils.invokeMethod(scheduler, "dispatchTask", task);
    }

    private int resolveRobotNum(OutTaskDO task) {
        return ReflectionTestUtils.invokeMethod(scheduler, "resolveRobotNum", task);
    }

    /**
     * 按方法名 + 参数个数反射调用调度器的私有方法。
     * <p>不用 {@code ReflectionTestUtils.invokeMethod}：它的泛型返回值会被断言重载
     * （{@code assertTrue(BooleanSupplier)}、{@code String.valueOf(char[])}）推成错误类型，
     * 运行时抛 ClassCastException；这里显式给出期望类型，转换责任清楚。</p>
     */
    private <T> T call(Class<T> type, String method, Object... args) {
        for (java.lang.reflect.Method candidate : OutboundTaskScheduler.class.getDeclaredMethods()) {
            if (!candidate.getName().equals(method) || candidate.getParameterCount() != args.length) {
                continue;
            }
            candidate.setAccessible(true);
            try {
                return type.cast(candidate.invoke(scheduler, args));
            } catch (ReflectiveOperationException exception) {
                throw new IllegalStateException(exception);
            }
        }
        throw new IllegalStateException("方法不存在或参数个数不匹配：" + method);
    }

    private OutTaskDO task() {
        OutTaskDO task = new OutTaskDO();
        task.setId(1L);
        task.setName("测试任务");
        task.setTenantCode("000000");
        task.setStatus(TaskStatusEnum.ENABLE);
        task.setRobotNum(1);
        task.setAgentRouteId(7L);
        task.setLineId("trunk_1");
        task.setRestSeconds(0);
        task.setTimes(null);
        task.setWeeks(null);
        return task;
    }

    private CallRouteDO route(Integer process, Boolean status) {
        CallRouteDO route = new CallRouteDO();
        route.setId(7L);
        route.setProcess(process);
        route.setStatus(status);
        return route;
    }

    private CallTrunkDO trunk(TrunkTypeEnum type, Boolean enabled) {
        CallTrunkDO trunk = new CallTrunkDO();
        trunk.setId(1L);
        trunk.setTrunkType(type);
        trunk.setEnabled(enabled);
        return trunk;
    }

    private EndpointsDO endpoint() {
        EndpointsDO endpoint = new EndpointsDO();
        endpoint.setId("trunk_1");
        endpoint.setPrefix("");
        endpoint.setCallerid("02258560001");
        endpoint.setWaitAnswerSeconds(60);
        return endpoint;
    }

    private OutTaskCallDO call(String phone) {
        OutTaskCallDO call = new OutTaskCallDO();
        call.setId(10L);
        call.setTaskId(1L);
        call.setPhone(phone);
        call.setStatus(OutCallStatusEnum.UN_PLAYING.getValue());
        return call;
    }

    private ManagerResponse response(String text) {
        ManagerResponse response = new ManagerResponse();
        response.setResponse(text);
        response.setMessage(text);
        return response;
    }
}
