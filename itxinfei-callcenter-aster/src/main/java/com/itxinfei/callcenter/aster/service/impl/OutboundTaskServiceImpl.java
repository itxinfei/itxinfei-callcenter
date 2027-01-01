package com.itxinfei.callcenter.aster.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.mybatisflex.core.update.UpdateWrapper;
import com.itxinfei.callcenter.aster.constants.CallHangStateEnum;
import com.itxinfei.callcenter.aster.constants.CallRouteProcessEnum;
import com.itxinfei.callcenter.aster.constants.OutCallStatusEnum;
import com.itxinfei.callcenter.aster.constants.TaskStartWayEnum;
import com.itxinfei.callcenter.aster.constants.TaskStatusEnum;
import com.itxinfei.callcenter.aster.constants.TrunkEndpoint;
import com.itxinfei.callcenter.aster.dbs.dao.dnc.CallDncDao;
import com.itxinfei.callcenter.aster.dbs.dao.ivr.CallRouteDao;
import com.itxinfei.callcenter.aster.dbs.dao.ivr.OutTaskCallDao;
import com.itxinfei.callcenter.aster.dbs.dao.ivr.OutTaskDao;
import com.itxinfei.callcenter.aster.dbs.dao.ivr.OutTaskLineDao;
import com.itxinfei.callcenter.aster.dbs.dao.ivr.mapper.OutTaskMapper;
import com.itxinfei.callcenter.aster.dbs.dao.outbound.mapper.OutboundStatsMapper;
import com.itxinfei.callcenter.aster.dbs.dao.outbound.mapper.OutboundTaskAdminMapper;
import com.itxinfei.callcenter.aster.dbs.dao.trunk.CallTrunkDao;
import com.itxinfei.callcenter.aster.dbs.entity.ivr.CallRouteDO;
import com.itxinfei.callcenter.aster.dbs.entity.ivr.OutTaskCallDO;
import com.itxinfei.callcenter.aster.dbs.entity.ivr.OutTaskDO;
import com.itxinfei.callcenter.aster.dbs.entity.trunk.CallTrunkDO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundCallbackPhoneVO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundImportResultVO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundPhoneImportVO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundPhoneQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundRouteOptionVO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundTaskCountVO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundTaskResultCountVO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundTaskPageVO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundTaskQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundTaskSaveVO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundPacingSampleVO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundTaskStatsVO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutTaskVO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.ReCallRule;
import com.itxinfei.callcenter.aster.pojo.vo.task.PhoneListVO;
import com.itxinfei.callcenter.aster.pojo.vo.trunk.TrunkVO;
import com.itxinfei.callcenter.aster.service.ICallTrunkService;
import com.itxinfei.callcenter.aster.service.IOutboundTaskService;
import com.itxinfei.callcenter.aster.service.support.PacingPlanner;
import com.itxinfei.callcenter.aster.service.support.RecallRules;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.itxinfei.callcenter.platform.dbs.page.PaginationContext;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantContextHolder;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 外呼任务管理实现。
 * <p>
 * 本模块只负责任务的配置、号码池与启停状态；真正按并发数拨号仍由外呼调度器消费
 * {@code status=1} 的任务和 {@code status=0} 的号码完成。这样管理端不会在预置数据或停用线路时误拨。
 *
 * @author itxinfei（心飞为你飞）
 */
@Service
@RequiredArgsConstructor
public class OutboundTaskServiceImpl extends BaseServiceImpl<OutTaskMapper, OutTaskDO>
        implements IOutboundTaskService {

    private static final int MAX_IMPORT_PHONES = 5000;

    /**
     * 单个任务可配置的外呼线路上限。池子再大也只是在几条中继间轮换，超过 10 条只是配置噪音。
     */
    private static final int MAX_LINE_POOL_SIZE = 10;

    /** 单条线路并发上限的取值范围，超出按业务错误处理 */
    private static final int MAX_LINE_CONCURRENT = 1000;

    /**
     * 预约回拨时间的解析格式，与前端时间选择器一致。
     */
    private static final DateTimeFormatter CALLBACK_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /**
     * 预约时间最多允许多久以后，防止把号码挂到半年后变成僵尸数据。
     */
    private static final int MAX_CALLBACK_DAYS = 90;

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    private final OutTaskCallDao outTaskCallDao;
    private final OutTaskDao outTaskDao;
    private final CallTrunkDao callTrunkDao;
    private final CallRouteDao callRouteDao;
    private final CallDncDao callDncDao;
    private final OutboundStatsMapper outboundStatsMapper;
    private final OutboundTaskAdminMapper outboundTaskAdminMapper;
    private final OutTaskLineDao outTaskLineDao;
    private final ICallTrunkService callTrunkService;

    // 预测拨号参数与调度器同 key：管理端只展示，真正生效在 OutboundTaskScheduler
    @Value("${itxinfei-callcenter.outbound.pacing.enabled:false}")
    private boolean pacingEnabled;

    @Value("${itxinfei-callcenter.outbound.pacing.target-hourly-per-robot:30}")
    private int pacingTargetHourly;

    @Value("${itxinfei-callcenter.outbound.pacing.min-concurrency:1}")
    private int pacingMinConcurrency;

    @Value("${itxinfei-callcenter.outbound.pacing.sample-limit:50}")
    private int pacingSampleLimit;

    @Override
    public Pg<OutboundTaskPageVO> page(OutboundTaskQueryVO query) {
        TaskStartWayEnum startWay = null;
        if (!Fc.isNull(query.getStartWay())) {
            startWay = startWayOf(query.getStartWay());
            CallcenterAssert.notNull(startWay, CallcenterError.Business, "启动方式不正确");
        }
        TaskStatusEnum status = null;
        if (!Fc.isNull(query.getStatus())) {
            status = statusOf(query.getStatus());
            CallcenterAssert.notNull(status, CallcenterError.Business, "任务状态不正确");
        }

        Pg<OutTaskDO> pg = getMapper().pageAs(PaginationContext.page(), Wrappers.getQueryWrapper()
                        .like(OutTaskDO::getName, query.getName(), Fc.isNotBlank(query.getName()))
                        .eq(OutTaskDO::getStartWay, startWay, !Fc.isNull(startWay))
                        .eq(OutTaskDO::getLineId, query.getLineId(), Fc.isNotBlank(query.getLineId()))
                        .eq(OutTaskDO::getStatus, status, !Fc.isNull(status))
                        .eq(OutTaskDO::getAgentRouteId, query.getAgentRouteId(), !Fc.isNull(query.getAgentRouteId()))
                        .orderBy(OutTaskDO::getPriorities, true)
                        .orderBy(OutTaskDO::getCreateTime, false),
                OutTaskDO.class);

        Map<Long, OutboundTaskCountVO> counts = new HashMap<>();
        for (OutboundTaskCountVO count : outboundStatsMapper.countByTask(TenantContextHolder.getTenantCode())) {
            counts.put(count.getTaskId(), count);
        }
        Map<Long, String> routeNames = new HashMap<>();
        Map<String, String> lineNumbers = new HashMap<>();
        List<Long> taskIds = pg.getList().stream().map(OutTaskDO::getId).toList();
        Map<Long, List<String>> lineIdsMap = outTaskLineDao.mapLineIds(taskIds);
        Map<Long, Map<String, Integer>> lineLimitMap = outTaskLineDao.mapMaxConcurrent(taskIds);

        List<OutboundTaskPageVO> rows = pg.getList().stream()
                .map(task -> convert(task, counts.get(task.getId()), routeNames, lineNumbers,
                        lineIdsMap.get(task.getId()), lineLimitMap.get(task.getId())))
                .toList();
        return Pg.of(pg.getTotal(), rows);
    }

    @Override
    public OutTaskDO detail(Long id) {
        CallcenterAssert.notNull(id, CallcenterError.Business, "任务ID不能为空");
        OutTaskDO task = getById(id);
        CallcenterAssert.notNull(task, CallcenterError.Business, "外呼任务不存在");
        task.setLineIds(linesOf(task.getId(), task));
        task.setLineConcurrency(outTaskLineDao.mapMaxConcurrent(List.of(id)).getOrDefault(id, Map.of()));
        return task;
    }

    @Override
    public OutTaskVO detailVO(Long id) {
        return toVO(detail(id));
    }

    @Override
    public List<OutboundRouteOptionVO> listRoutes() {
        return callRouteDao.list(Wrappers.getQueryWrapper()
                        .eq(CallRouteDO::getProcess, CallRouteProcessEnum.OUTEND.getValue())
                        .eq(CallRouteDO::getStatus, Boolean.TRUE)
                        .orderBy(CallRouteDO::getPriority, true))
                .stream()
                .map(route -> {
                    OutboundRouteOptionVO option = new OutboundRouteOptionVO();
                    option.setId(route.getId());
                    option.setRouteCode(route.getRouteCode());
                    option.setRouteName(route.getRouteName());
                    return option;
                })
                .toList();
    }

    @Override
    public List<TrunkVO> listTrunks() {
        // 复用中继服务的列表出参映射，避免同一份转换写两遍
        return callTrunkService.listEnabled().stream()
                .filter(trunk -> trunk.getTrunkType() != null && trunk.getTrunkType().canOutbound())
                .toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean create(OutboundTaskSaveVO request) {
        OutTaskDO task = new OutTaskDO();
        List<String> lines = fill(task, request, null);
        task.setStatus(TaskStatusEnum.DISABLE);
        task.setAutoStarted(Boolean.FALSE);
        boolean saved = save(task);
        outTaskLineDao.saveLines(task.getId(), lines, resolveLineLimits(lines, request.getLineConcurrency()));
        return saved;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateTask(OutboundTaskSaveVO request) {
        CallcenterAssert.notNull(request.getId(), CallcenterError.Business, "任务ID不能为空");
        OutTaskDO old = getById(request.getId());
        CallcenterAssert.notNull(old, CallcenterError.Business, "外呼任务不存在");
        CallcenterAssert.notTrue(old.getStatus() == TaskStatusEnum.ENABLE, CallcenterError.Business,
                "任务进行中不能编辑，请先暂停");
        OutTaskDO task = new OutTaskDO();
        List<String> lines = fill(task, request, old);
        task.setStatus(old.getStatus());
        boolean scheduleChanged = old.getStartWay() != task.getStartWay()
                || !Objects.equals(old.getStartDate(), task.getStartDate())
                || !Objects.equals(old.getTimes(), task.getTimes())
                || !Objects.equals(old.getWeeks(), task.getWeeks())
                || !Objects.equals(old.getIsWeekend(), task.getIsWeekend())
                || !Objects.equals(old.getWeekendTimes(), task.getWeekendTimes());
        task.setAutoStarted(scheduleChanged ? Boolean.FALSE : Boolean.TRUE.equals(old.getAutoStarted()));
        boolean updated = outboundTaskAdminMapper.updateAllFields(task,
                join(task.getTimes()),
                join(task.getWeeks()),
                join(task.getWeekendTimes()),
                join(task.getReCallStatus()),
                task.getReCallPolicy()) > 0;
        outTaskLineDao.saveLines(task.getId(), lines, resolveLineLimits(lines, request.getLineConcurrency()));
        return updated;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        OutTaskDO task = getById(id);
        CallcenterAssert.notNull(task, CallcenterError.Business, "外呼任务不存在");
        CallcenterAssert.notTrue(task.getStatus() == TaskStatusEnum.ENABLE, CallcenterError.Business,
                "任务进行中不能删除，请先暂停");
        CallcenterAssert.notTrue(outTaskCallDao.exists(Wrappers.getQueryWrapper()
                        .eq(OutTaskCallDO::getTaskId, id)
                        .eq(OutTaskCallDO::getStatus, OutCallStatusEnum.PLAYING.getValue())),
                CallcenterError.Business, "还有号码正在拨打，请稍后再删除");
        outTaskCallDao.remove(Wrappers.getQueryWrapper().eq(OutTaskCallDO::getTaskId, id));
        outTaskLineDao.removeByTask(id);
        return removeById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean start(Long id) {
        OutTaskDO task = getById(id);
        CallcenterAssert.notNull(task, CallcenterError.Business, "外呼任务不存在");
        if (task.getStatus() == TaskStatusEnum.ENABLE) {
            return true;
        }
        CallcenterAssert.notTrue(task.getStatus() == TaskStatusEnum.FINISH, CallcenterError.Business,
                "任务已结束，请先导入新号码再启动");
        checkRoute(task.getAgentRouteId());
        // 历史任务没有线路池，启动时用首选线路补建；此后调度统一读池，不再区分新老任务
        List<String> lines = outTaskLineDao.listLineIds(id);
        if (lines.isEmpty()) {
            checkTrunk(task.getLineId());
            outTaskLineDao.saveLines(id, List.of(task.getLineId()));
        } else {
            for (String line : lines) {
                checkTrunk(line);
            }
        }
        CallcenterAssert.isTrue(hasCallable(task), CallcenterError.Business,
                "没有待拨打号码，也没有满足重呼条件的号码");
        boolean started = changeStatus(id, TaskStatusEnum.ENABLE);
        if (started) {
            outTaskDao.markStarted(id);
        }
        return started;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean pause(Long id) {
        OutTaskDO task = getById(id);
        CallcenterAssert.notNull(task, CallcenterError.Business, "外呼任务不存在");
        CallcenterAssert.notTrue(task.getStatus() == TaskStatusEnum.FINISH, CallcenterError.Business,
                "任务已结束，不能暂停");
        if (task.getStatus() == TaskStatusEnum.DISABLE) {
            return true;
        }
        return changeStatus(id, TaskStatusEnum.DISABLE);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean finish(Long id) {
        OutTaskDO task = getById(id);
        CallcenterAssert.notNull(task, CallcenterError.Business, "外呼任务不存在");
        if (task.getStatus() == TaskStatusEnum.FINISH) {
            return true;
        }
        CallcenterAssert.notTrue(task.getStatus() == TaskStatusEnum.DISABLE, CallcenterError.Business,
                "任务未开始，无需结束");
        return changeStatus(id, TaskStatusEnum.FINISH);
    }

    @Override
    public OutboundTaskStatsVO stats(Long id) {
        OutTaskDO task = detail(id);
        OutboundTaskStatsVO stats = emptyStats(id);
        for (OutboundTaskCountVO count : outboundStatsMapper.countByTask(TenantContextHolder.getTenantCode())) {
            if (count.getTaskId().equals(id)) {
                stats.setTotal(count.getTotal());
                stats.setWait(count.getWaitCount());
                stats.setPlayed(count.getPlayedCount());
                stats.setPlaying(count.getPlayingCount());
                break;
            }
        }
        fillPacing(stats, task);
        stats.setResultDist(resultDistribution(id));
        return stats;
    }

    /**
     * 结果分布：与号码列表按「拨打结果」筛选同源（同任务、status=1），
     * 码名走 CallHangStateEnum，未知码原样标注，未回传结果的单独成组，保证各组之和等于 played。
     */
    private List<OutboundTaskResultCountVO> resultDistribution(Long taskId) {
        List<OutboundTaskResultCountVO> rows = outboundStatsMapper.resultCount(taskId, TenantContextHolder.getTenantCode());
        for (OutboundTaskResultCountVO row : rows) {
            Integer code = row.getCallResult();
            CallHangStateEnum state = code == null ? null : CallHangStateEnum.valueOf(code);
            if (state != null) {
                row.setCallResultName(state.getName());
            } else if (code != null && code != -1) {
                row.setCallResultName("其他(" + code + ")");
            } else {
                row.setCallResultName("未出结果");
            }
        }
        return rows;
    }

    /**
     * 预测样本并入号码量统计：调度器按同一公式实时调并发，管理端把「样本—接通率—建议并发」
     * 展示出来，运营才知道并发为什么被压/被放。样本不足时 plannedConcurrency 等于配置上限。
     */
    private void fillPacing(OutboundTaskStatsVO stats, OutTaskDO task) {
        stats.setPacingEnabled(pacingEnabled);
        stats.setTaskPacingEnabled(task.getPacingEnabled());
        int configured = Fc.toInt(task.getRobotNum(), 1);
        stats.setRobotNum(task.getRobotNum());
        OutboundPacingSampleVO sample = outboundStatsMapper.pacingSample(task.getId(), pacingSampleLimit);
        int sampleSize = sample == null || sample.getSampleSize() == null ? 0 : sample.getSampleSize();
        Double rate = sample == null ? null : sample.getAnswerRate();
        Integer talk = sample == null ? null : sample.getAvgTalkSeconds();
        stats.setSampleSize(sampleSize);
        stats.setAnswerRate(rate);
        stats.setAvgTalkSeconds(talk);
        // 与调度器 resolveRobotNum 同口径：任务级开关显式关掉时不再套公式，直接展示固定并发，
        // 否则运营看到的"建议并发"和实际在跑的路数不一致
        boolean effective = task.getPacingEnabled() != null
                ? Boolean.TRUE.equals(task.getPacingEnabled()) : pacingEnabled;
        double answerRate = rate == null ? Double.NaN : rate;
        int planned = effective
                ? PacingPlanner.plan(configured, pacingTargetHourly, answerRate, talk,
                        Fc.toInt(task.getRestSeconds(), 0), sampleSize, pacingMinConcurrency)
                : configured;
        stats.setPlannedConcurrency(planned);
    }

    @Override
    public Pg<PhoneListVO> phones(Long taskId, OutboundPhoneQueryVO query) {
        detail(taskId);
        CallHangStateEnum callResult = null;
        if (!Fc.isNull(query.getCallResult())) {
            callResult = CallHangStateEnum.valueOf(query.getCallResult());
            CallcenterAssert.notNull(callResult, CallcenterError.Business, "拨打结果不正确");
        }
        return outTaskCallDao.getMapper().pageAs(PaginationContext.page(), Wrappers.getQueryWrapper()
                        .eq(OutTaskCallDO::getTaskId, taskId)
                        .like(OutTaskCallDO::getPhone, query.getPhone(), Fc.isNotBlank(query.getPhone()))
                        .eq(OutTaskCallDO::getStatus, query.getStatus(), !Fc.isNull(query.getStatus()))
                        .eq(OutTaskCallDO::getCallResult, callResult, !Fc.isNull(callResult))
                        .orderBy(OutTaskCallDO::getCreateTime, false),
                PhoneListVO.class);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OutboundImportResultVO importPhones(Long taskId, OutboundPhoneImportVO request) {
        OutTaskDO task = detail(taskId);
        CallcenterAssert.notTrue(task.getStatus() == TaskStatusEnum.ENABLE, CallcenterError.Business,
                "任务进行中不能导入号码，请先暂停");

        List<String> phones = parsePhones(request.getPhones());
        CallcenterAssert.isTrue(!phones.isEmpty(), CallcenterError.Business, "没有解析到有效号码");
        CallcenterAssert.isTrue(phones.size() <= MAX_IMPORT_PHONES, CallcenterError.Business,
                "单次最多导入 " + MAX_IMPORT_PHONES + " 个号码");
        int duplicateSkipped = 0;
        if (Boolean.TRUE.equals(task.getIsDuplicates())) {
            List<String> distinct = new ArrayList<>(new LinkedHashSet<>(phones));
            duplicateSkipped += phones.size() - distinct.size();
            phones = distinct;
        }
        if (Boolean.TRUE.equals(task.getIsDuplicates()) && !phones.isEmpty()) {
            Set<String> exists = new HashSet<>(outTaskCallDao.list(Wrappers.getQueryWrapper()
                            .select(OutTaskCallDO::getPhone)
                            .eq(OutTaskCallDO::getTaskId, taskId)
                            .in(OutTaskCallDO::getPhone, phones))
                    .stream().map(OutTaskCallDO::getPhone).toList());
            int before = phones.size();
            phones.removeIf(exists::contains);
            duplicateSkipped += before - phones.size();
        }

        // 禁呼预检：命中启用名单的号码直接剔除，不入号码池，避免发起后才被调度器拦掉
        int dncBlocked = 0;
        if (!phones.isEmpty()) {
            Set<String> blocked = callDncDao.listEnabledPhones(phones);
            if (!blocked.isEmpty()) {
                int before = phones.size();
                phones = phones.stream().filter(phone -> !blocked.contains(phone)).toList();
                dncBlocked = before - phones.size();
            }
        }

        String callParams = request.getParams() == null || request.getParams().isEmpty()
                ? null : JSONUtil.toJsonStr(request.getParams());
        // 整批共享的预约时间：为空表示随时可拨，有值时每条号码都等到点才发起
        LocalDateTime callbackTime = Fc.isBlank(request.getNextCallTime())
                ? null : parseNextCallTime(request.getNextCallTime());
        List<OutTaskCallDO> calls = phones.stream().map(phone -> {
            OutTaskCallDO call = new OutTaskCallDO();
            call.setTaskId(taskId);
            call.setPhone(phone);
            call.setCallParams(callParams);
            call.setStatus(OutCallStatusEnum.UN_PLAYING.getValue());
            call.setCount(0);
            call.setNextCallTime(callbackTime);
            return call;
        }).toList();
        if (!calls.isEmpty()) {
            CallcenterAssert.isTrue(outTaskCallDao.saveBatch(calls), CallcenterError.Business,
                    "号码写入失败，请稍后重试");
        }
        if (task.getStatus() == TaskStatusEnum.FINISH && !calls.isEmpty()) {
            changeStatus(taskId, TaskStatusEnum.DISABLE);
            // 结束只代表本轮号码拨完；重新导入号码后，定时任务应能再次参与自动启动
            outTaskDao.resetAutoStarted(taskId);
        }
        return new OutboundImportResultVO(calls.size(), dncBlocked, duplicateSkipped);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean addCallbackPhone(Long taskId, OutboundCallbackPhoneVO request) {
        CallcenterAssert.notNull(request, CallcenterError.Business, "预约回拨参数不能为空");
        OutTaskDO task = detail(taskId);
        CallcenterAssert.notTrue(task.getStatus() == TaskStatusEnum.ENABLE, CallcenterError.Business,
                "任务进行中不能添加预约回拨，请先暂停");
        List<String> phones = parsePhones(request.getPhone());
        CallcenterAssert.isTrue(phones.size() == 1, CallcenterError.Business, "预约回拨一次只能提交一个号码");
        String phone = phones.get(0);
        LocalDateTime when = parseNextCallTime(request.getNextCallTime());

        // 同一任务同一号码已有未拨打记录时只改约时间，避免坐席连点建出两条
        OutTaskCallDO exist = outTaskCallDao.getOne(Wrappers.getQueryWrapper()
                .eq(OutTaskCallDO::getTaskId, taskId)
                .eq(OutTaskCallDO::getPhone, phone)
                .eq(OutTaskCallDO::getStatus, OutCallStatusEnum.UN_PLAYING.getValue())
                .limit(1));
        if (exist != null) {
            exist.setNextCallTime(when);
            return outTaskCallDao.updateById(exist);
        }
        String callParams = request.getParams() == null || request.getParams().isEmpty()
                ? null : JSONUtil.toJsonStr(request.getParams());
        OutTaskCallDO call = new OutTaskCallDO();
        call.setTaskId(taskId);
        call.setPhone(phone);
        call.setCallParams(callParams);
        call.setStatus(OutCallStatusEnum.UN_PLAYING.getValue());
        call.setCount(0);
        call.setNextCallTime(when);
        return outTaskCallDao.save(call);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean removePhone(Long taskId, Long phoneId) {
        detail(taskId);
        OutTaskCallDO call = outTaskCallDao.getById(phoneId);
        CallcenterAssert.notNull(call, CallcenterError.Business, "号码记录不存在");
        CallcenterAssert.isTrue(call.getTaskId().equals(taskId), CallcenterError.Business, "号码不属于该任务");
        CallcenterAssert.isTrue(call.getStatus() != null
                        && call.getStatus().equals(OutCallStatusEnum.UN_PLAYING.getValue()), CallcenterError.Business,
                "已拨打或拨打中的号码不能删除");
        return outTaskCallDao.removeById(phoneId);
    }

    private List<String> fill(OutTaskDO task, OutboundTaskSaveVO request, OutTaskDO old) {
        CallcenterAssert.notNull(request, CallcenterError.Business, "任务参数不能为空");
        task.setId(old == null ? request.getId() : old.getId());

        task.setName(StrUtil.trimToNull(request.getName()));
        CallcenterAssert.notNull(task.getName(), CallcenterError.Business, "任务名称不能为空");
        CallcenterAssert.isTrue(task.getName().length() <= 100, CallcenterError.Business, "任务名称不能超过 100 个字符");
        checkNameUnique(task.getName(), task.getId());

        task.setPriorities(request.getPriorities() == null ? 1 : request.getPriorities());
        CallcenterAssert.isTrue(task.getPriorities() >= 1 && task.getPriorities() <= 100, CallcenterError.Business,
                "优先级需在 1-100 之间");
        task.setRestSeconds(request.getRestSeconds() == null ? 0 : request.getRestSeconds());
        CallcenterAssert.isTrue(task.getRestSeconds() >= 0 && task.getRestSeconds() <= 3600, CallcenterError.Business,
                "休息间隔需在 0-3600 秒之间");

        TaskStartWayEnum startWay = startWayOf(request.getStartWay());
        CallcenterAssert.notNull(startWay, CallcenterError.Business, "启动方式只支持手动或定时");
        task.setStartWay(startWay);
        task.setStartDate(parseStartDate(request.getStartDate()));
        if (startWay == TaskStartWayEnum.TIMING) {
            CallcenterAssert.notNull(task.getStartDate(), CallcenterError.Business, "定时启动必须填写开始日期");
        }

        task.setTimes(normalizeTimes(request.getTimes(), "拨打时间段"));
        task.setWeeks(normalizeWeeks(request.getWeeks()));
        task.setIsWeekend(Boolean.TRUE.equals(request.getIsWeekend()));
        if (task.getIsWeekend()) {
            task.setWeekendTimes(normalizeTimes(request.getWeekendTimes(), "周末拨打时间段"));
        } else {
            task.setWeekendTimes(null);
        }

        task.setRobotNum(request.getRobotNum() == null ? 1 : request.getRobotNum());
        CallcenterAssert.isTrue(task.getRobotNum() >= 1 && task.getRobotNum() <= 50, CallcenterError.Business,
                "并发机器人数需在 1-50 之间");

        // 预测拨号任务级开关：不传=跟随全局配置，显式传值=按任务覆盖
        task.setPacingEnabled(request.getPacingEnabled());

        CallcenterAssert.notNull(request.getAgentRouteId(), CallcenterError.Business, "请选择呼出模板");
        task.setAgentRouteId(request.getAgentRouteId());
        checkRoute(task.getAgentRouteId());

        List<String> lines = resolveLines(request);
        task.setLineId(lines.get(0));

        task.setIsReCall(Boolean.TRUE.equals(request.getIsReCall()));
        if (Boolean.TRUE.equals(task.getIsReCall())) {
            List<ReCallRule> policy = normalizeReCallPolicy(request.getReCallPolicy(),
                    request.getReCallStatus(), request.getReCallNum(), request.getReCallMinutes());
            if (!policy.isEmpty()) {
                // 优先按分级策略存；旧字段仍写入统一阈值口径，兼容只读老字段的消费方
                task.setReCallPolicy(JSONUtil.toJsonStr(policy));
                task.setReCallStatus(policy.stream().map(ReCallRule::getResult).toList());
                task.setReCallNum(policy.get(0).getTimes());
                task.setReCallMinutes(policy.get(0).getMinutes());
            } else {
                task.setReCallPolicy(null);
                task.setReCallStatus(normalizeCallResults(request.getReCallStatus()));
                task.setReCallNum(request.getReCallNum() == null ? 1 : request.getReCallNum());
                CallcenterAssert.isTrue(task.getReCallNum() >= 1 && task.getReCallNum() <= 10, CallcenterError.Business,
                        "重呼次数需在 1-10 之间");
                task.setReCallMinutes(request.getReCallMinutes() == null ? 5 : request.getReCallMinutes());
                CallcenterAssert.isTrue(task.getReCallMinutes() >= 1 && task.getReCallMinutes() <= 1440,
                        CallcenterError.Business, "重呼间隔需在 1-1440 分钟之间");
            }
        } else {
            task.setReCallPolicy(null);
            task.setReCallStatus(null);
            task.setReCallNum(null);
            task.setReCallMinutes(null);
        }

        task.setIsDuplicates(Boolean.TRUE.equals(request.getIsDuplicates()));
        return lines;
    }

    /**
     * 合并首选线路与附加线路为线路池：保序去重，首条固定是首选线路；
     * 每条都必须是启用且支持呼出的本系统端点，避免调度时才发现某条线不可用。
     */
    private List<String> resolveLines(OutboundTaskSaveVO request) {
        String primary = StrUtil.trimToNull(request.getLineId());
        CallcenterAssert.notNull(primary, CallcenterError.Business, "请选择外呼线路");
        Set<String> merged = new LinkedHashSet<>();
        merged.add(primary);
        if (!Fc.isNull(request.getExtraLineIds())) {
            for (String extra : request.getExtraLineIds()) {
                String trimmed = StrUtil.trimToNull(extra);
                if (!Fc.isNull(trimmed)) {
                    merged.add(trimmed);
                }
            }
        }
        CallcenterAssert.isTrue(merged.size() <= MAX_LINE_POOL_SIZE, CallcenterError.Business,
                "外呼线路最多配置 " + MAX_LINE_POOL_SIZE + " 条");
        List<String> lines = new ArrayList<>(merged);
        for (String line : lines) {
            checkTrunk(line);
        }
        return lines;
    }

    /**
     * 把前端传的「线路ID→并发上限」裁剪成当前线路池的子集：
     * 只保留池内线路，未配的视为不限；非法值（<1 或超上限）直接报错而不是默默截断。
     */
    private Map<String, Integer> resolveLineLimits(List<String> lines, Map<String, Integer> raw) {
        if (Fc.isNull(raw) || raw.isEmpty()) {
            return Map.of();
        }
        Set<String> pool = new HashSet<>(lines);
        Map<String, Integer> limits = new HashMap<>();
        for (Map.Entry<String, Integer> entry : raw.entrySet()) {
            String lineId = StrUtil.trimToNull(entry.getKey());
            if (Fc.isNull(lineId) || !pool.contains(lineId)) {
                continue;
            }
            Integer limit = entry.getValue();
            CallcenterAssert.isTrue(!Fc.isNull(limit), CallcenterError.Business,
                    "线路 " + lineId + " 的并发上限不能为空");
            CallcenterAssert.isTrue(limit >= 1 && limit <= MAX_LINE_CONCURRENT, CallcenterError.Business,
                    "线路 " + lineId + " 的并发上限需在 1-" + MAX_LINE_CONCURRENT + " 之间");
            limits.put(lineId, limit);
        }
        return limits;
    }

    /**
     * 取任务的线路池；历史任务尚未回填时回落到首选线路，保证返回值非空。
     */
    private List<String> linesOf(Long taskId, OutTaskDO task) {
        List<String> lines = outTaskLineDao.listLineIds(taskId);
        return lines.isEmpty() ? List.of(task.getLineId()) : lines;
    }

    private void checkNameUnique(String name, Long excludeId) {
        var wrapper = Wrappers.getQueryWrapper().eq(OutTaskDO::getName, name);
        if (!Fc.isNull(excludeId)) {
            wrapper.ne(OutTaskDO::getId, excludeId);
        }
        CallcenterAssert.isTrue(getOne(wrapper) == null, CallcenterError.Business, "任务名称已存在");
    }

    private void checkRoute(Long agentRouteId) {
        CallRouteDO route = callRouteDao.getById(agentRouteId);
        CallcenterAssert.notNull(route, CallcenterError.Business, "呼出模板不存在");
        CallcenterAssert.isTrue(route.getProcess() != null
                        && route.getProcess().equals(CallRouteProcessEnum.OUTEND.getValue()), CallcenterError.Business,
                "所选模板不是呼出流程");
        CallcenterAssert.isTrue(route.getStatus() == Boolean.TRUE, CallcenterError.Business, "呼出模板未启用");
    }

    private void checkTrunk(String lineId) {
        CallcenterAssert.notNull(lineId, CallcenterError.Business, "请选择外呼线路");
        CallcenterAssert.isTrue(TrunkEndpoint.isValid(lineId), CallcenterError.Business,
                "外呼线路必须是本系统中继的端点标识（trunk_*）");
        Long trunkId = TrunkEndpoint.parse(lineId);
        CallcenterAssert.notNull(trunkId, CallcenterError.Business, "外呼线路端点标识不正确：" + lineId);
        CallTrunkDO trunk = callTrunkDao.getById(trunkId);
        CallcenterAssert.notNull(trunk, CallcenterError.Business, "外呼线路不存在");
        CallcenterAssert.isTrue(Boolean.TRUE.equals(trunk.getEnabled()), CallcenterError.Business, "外呼线路未启用");
        CallcenterAssert.isTrue(trunk.getTrunkType() != null && trunk.getTrunkType().canOutbound(),
                CallcenterError.Business, "所选线路不支持呼出");
    }

    private boolean hasCallable(OutTaskDO task) {
        if (outTaskCallDao.exists(Wrappers.getQueryWrapper()
                .eq(OutTaskCallDO::getTaskId, task.getId())
                .eq(OutTaskCallDO::getStatus, OutCallStatusEnum.UN_PLAYING.getValue()))) {
            return true;
        }
        RecallRules recall = RecallRules.of(task);
        if (!recall.enabled()) {
            return false;
        }
        // 启动时只看「还有没有次数没用完的候选」，不卡重呼间隔：到点取号由 nextCallable 判
        return outTaskCallDao.exists(Wrappers.getQueryWrapper()
                .eq(OutTaskCallDO::getTaskId, task.getId())
                .eq(OutTaskCallDO::getStatus, OutCallStatusEnum.PLAYED.getValue())
                .lt(OutTaskCallDO::getCount, recall.maxTimes())
                .in(OutTaskCallDO::getCallResult, recall.results()));
    }

    private boolean changeStatus(Long id, TaskStatusEnum status) {
        return update(UpdateWrapper.of(OutTaskDO.class).set(OutTaskDO::getStatus, status).toEntity(),
                Wrappers.getQueryWrapper().eq(OutTaskDO::getId, id));
    }

    private OutboundTaskPageVO convert(OutTaskDO task, OutboundTaskCountVO count,
                                       Map<Long, String> routeNames, Map<String, String> lineNumbers,
                                       List<String> lineIds, Map<String, Integer> lineConcurrency) {
        OutboundTaskPageVO vo = new OutboundTaskPageVO();
        vo.setId(task.getId());
        vo.setName(task.getName());
        vo.setPriorities(task.getPriorities());
        vo.setRestSeconds(task.getRestSeconds());
        vo.setStartWay(task.getStartWay() == null ? null : task.getStartWay().getValue());
        vo.setStartDate(task.getStartDate());
        vo.setTimes(task.getTimes());
        vo.setWeeks(task.getWeeks());
        vo.setIsWeekend(task.getIsWeekend());
        vo.setWeekendTimes(task.getWeekendTimes());
        vo.setRobotNum(task.getRobotNum());
        vo.setAgentRouteId(task.getAgentRouteId());
        vo.setRouteName(routeNames.computeIfAbsent(task.getAgentRouteId(), id -> {
            CallRouteDO route = id == null ? null : callRouteDao.getById(id);
            return route == null ? null : route.getRouteName();
        }));
        vo.setLineId(task.getLineId());
        vo.setLineIds(lineIds == null || lineIds.isEmpty() ? List.of(task.getLineId()) : lineIds);
        vo.setLineConcurrency(lineConcurrency == null ? Map.of() : lineConcurrency);
        vo.setLineNumber(lineNumbers.computeIfAbsent(task.getLineId(), this::lineNumber));
        vo.setIsReCall(task.getIsReCall());
        vo.setReCallStatus(task.getReCallStatus());
        vo.setReCallNum(task.getReCallNum());
        vo.setReCallMinutes(task.getReCallMinutes());
        vo.setReCallPolicy(RecallRules.of(task).rules());
        vo.setIsDuplicates(task.getIsDuplicates());
        vo.setStatus(task.getStatus() == null ? TaskStatusEnum.DISABLE.getStatus() : task.getStatus().getStatus());
        vo.setTotalCallNum(count == null ? 0L : count.getTotal());
        vo.setWaitCallNum(count == null ? 0L : count.getWaitCount());
        vo.setPlayedCallNum(count == null ? 0L : count.getPlayedCount());
        vo.setPlayingCallNum(count == null ? 0L : count.getPlayingCount());
        vo.setCreateTime(task.getCreateTime());
        return vo;
    }

    /**
     * 详情出参映射：同名同类型整体拷贝，只保留任务自身业务字段与页面在用的 createTime。
     */
    private OutTaskVO toVO(OutTaskDO task) {
        OutTaskVO vo = new OutTaskVO();
        BeanUtils.copyProperties(task, vo);
        return vo;
    }

    private String lineNumber(String lineId) {
        Long trunkId = TrunkEndpoint.parse(lineId);
        if (trunkId == null) {
            return null;
        }
        CallTrunkDO trunk = callTrunkDao.getById(trunkId);
        return trunk == null ? null : trunk.getLineNumber();
    }

    private OutboundTaskStatsVO emptyStats(Long taskId) {
        OutboundTaskStatsVO stats = new OutboundTaskStatsVO();
        stats.setTaskId(taskId);
        stats.setTotal(0L);
        stats.setWait(0L);
        stats.setPlayed(0L);
        stats.setPlaying(0L);
        return stats;
    }

    private List<String> parsePhones(String text) {
        CallcenterAssert.notNull(text, CallcenterError.Business, "号码不能为空");
        List<String> invalid = new ArrayList<>();
        List<String> phones = new ArrayList<>();
        for (String token : text.split("[\\s,，;；]+")) {
            if (Fc.isBlank(token)) {
                continue;
            }
            String phone = token.replaceAll("[\\s\\-()]", "");
            if (phone.startsWith("+86")) {
                phone = phone.substring(3);
            } else if (phone.startsWith("86") && phone.length() == 13) {
                phone = phone.substring(2);
            }
            if (!phone.matches("^\\d{5,11}$")) {
                invalid.add(token);
                continue;
            }
            phones.add(phone);
        }
        CallcenterAssert.isTrue(invalid.isEmpty(), CallcenterError.Business,
                "有 " + invalid.size() + " 个号码格式不正确（支持 5-11 位数字，可带 +86）："
                        + String.join("、", invalid.stream().limit(5).toList()));
        return phones;
    }

    private List<String> normalizeTimes(List<String> values, String label) {
        CallcenterAssert.notNull(values, CallcenterError.Business, label + "不能为空");
        List<String> source = values.stream()
                .filter(Fc::isNotBlank)
                .flatMap(value -> Arrays.stream(value.split("[,，;；\\n]+")))
                .toList();
        CallcenterAssert.isTrue(!source.isEmpty() && source.size() <= 6, CallcenterError.Business,
                label + "需配置 1-6 段");
        List<String> result = new ArrayList<>();
        for (String value : source) {
            String[] parts = value.trim().split("[~-]", -1);
            CallcenterAssert.isTrue(parts.length == 2, CallcenterError.Business, label + "格式应为 HH:mm-HH:mm");
            int start = minutes(parts[0], label);
            int end = minutes(parts[1], label);
            CallcenterAssert.isTrue(end > start, CallcenterError.Business,
                    label + "结束时间必须晚于开始时间，不支持跨天：" + value);
            result.add(String.format("%02d:%02d~%02d:%02d", start / 60, start % 60, end / 60, end % 60));
        }
        return result;
    }

    private int minutes(String text, String label) {
        String[] parts = text.trim().split(":", -1);
        CallcenterAssert.isTrue(parts.length == 2, CallcenterError.Business, label + "格式应为 HH:mm");
        int hour = 0;
        int minute = 0;
        try {
            hour = Integer.parseInt(parts[0]);
            minute = Integer.parseInt(parts[1]);
        } catch (NumberFormatException exception) {
            CallcenterAssert.isTrue(false, CallcenterError.Business, label + "时间格式不正确：" + text);
        }
        CallcenterAssert.isTrue(hour >= 0 && hour <= 23 && minute >= 0 && minute <= 59, CallcenterError.Business,
                label + "时间超出范围：" + text);
        return hour * 60 + minute;
    }

    private List<Integer> normalizeWeeks(List<Integer> values) {
        CallcenterAssert.notNull(values, CallcenterError.Business, "拨打星期不能为空");
        CallcenterAssert.isTrue(values.stream().noneMatch(Fc::isNull), CallcenterError.Business, "星期不能为空值");
        List<Integer> weeks = values.stream()
                .distinct()
                .sorted()
                .toList();
        CallcenterAssert.isTrue(!weeks.isEmpty() && weeks.size() <= 7, CallcenterError.Business, "请选择 1-7 个星期");
        for (Integer week : weeks) {
            CallcenterAssert.isTrue(week >= 1 && week <= 7, CallcenterError.Business, "星期取值需在 1-7 之间");
        }
        return weeks;
    }

    /**
     * 规范化分级重呼策略：
     * <ul>
     *   <li>传了 {@code reCallPolicy} 就按它来，逐条校验并去重（同一结果只留第一条）；</li>
     *   <li>没传则把旧的统一阈值摊成「每结果一条规则」，行为与旧版完全一致；</li>
     *   <li>两者都没有时返回空列表，由调用方回落到旧的必填校验去报错。</li>
     * </ul>
     */
    private List<ReCallRule> normalizeReCallPolicy(List<ReCallRule> values, List<Integer> legacyStatus,
                                                    Integer legacyNum, Integer legacyMinutes) {
        if (!Fc.isNull(values)) {
            Set<Integer> seen = new HashSet<>();
            List<ReCallRule> rules = new ArrayList<>();
            for (ReCallRule rule : values) {
                if (RecallRules.usable(rule) && seen.add(rule.getResult())) {
                    rules.add(rule);
                }
            }
            CallcenterAssert.isTrue(!rules.isEmpty(), CallcenterError.Business, "重呼策略不能为空，请至少配置一条");
            CallcenterAssert.isTrue(rules.size() <= RecallRules.MAX_RULES, CallcenterError.Business,
                    "重呼策略最多配置 " + RecallRules.MAX_RULES + " 条");
            return rules;
        }
        List<ReCallRule> rules = new ArrayList<>();
        if (legacyStatus != null && !legacyStatus.isEmpty()) {
            int times = Math.max(1, Math.min(10, Fc.toInt(legacyNum, 1)));
            int minutes = Math.max(1, Math.min(1440, Fc.toInt(legacyMinutes, 5)));
            for (Integer value : normalizeCallResults(legacyStatus)) {
                rules.add(new ReCallRule(value, times, minutes));
            }
        }
        return rules;
    }

    /** 预约时间解析：yyyy-MM-dd HH:mm，必须晚于当前至少 1 分钟且不超过 90 天 */
    private LocalDateTime parseNextCallTime(String value) {
        CallcenterAssert.isTrue(Fc.isNotBlank(value), CallcenterError.Business, "预约拨打时间不能为空");
        LocalDateTime when;
        try {
            when = LocalDateTime.parse(value.trim(), CALLBACK_TIME_FORMATTER);
        } catch (DateTimeParseException exception) {
            CallcenterAssert.isTrue(false, CallcenterError.Business,
                    "预约时间格式应为 yyyy-MM-dd HH:mm：" + value);
            return null;
        }
        LocalDateTime now = LocalDateTime.now(ZONE);
        CallcenterAssert.isTrue(when.isAfter(now.plusMinutes(1)), CallcenterError.Business,
                "预约时间必须晚于当前时间至少 1 分钟");
        CallcenterAssert.isTrue(!when.isAfter(now.plusDays(MAX_CALLBACK_DAYS)), CallcenterError.Business,
                "预约时间最长不能超过 " + MAX_CALLBACK_DAYS + " 天");
        return when;
    }

    private List<Integer> normalizeCallResults(List<Integer> values) {
        CallcenterAssert.notNull(values, CallcenterError.Business, "开启重呼后必须选择触发重呼的结果");
        List<Integer> results = values.stream().distinct().toList();
        CallcenterAssert.isTrue(!results.isEmpty(), CallcenterError.Business, "开启重呼后必须选择触发重呼的结果");
        for (Integer value : results) {
            CallcenterAssert.notNull(CallHangStateEnum.valueOf(value), CallcenterError.Business,
                    "重呼结果不在支持范围：" + value);
        }
        return results;
    }

    private TaskStartWayEnum startWayOf(Integer value) {
        if (Fc.isNull(value)) {
            return null;
        }
        return TaskStartWayEnum.MANUALLY.getValue().equals(value) ? TaskStartWayEnum.MANUALLY
                : TaskStartWayEnum.TIMING.getValue().equals(value) ? TaskStartWayEnum.TIMING : null;
    }

    private TaskStatusEnum statusOf(Integer value) {
        if (Fc.isNull(value)) {
            return null;
        }
        return TaskStatusEnum.DISABLE.getStatus().equals(value) ? TaskStatusEnum.DISABLE
                : TaskStatusEnum.ENABLE.getStatus().equals(value) ? TaskStatusEnum.ENABLE
                : TaskStatusEnum.FINISH.getStatus().equals(value) ? TaskStatusEnum.FINISH : null;
    }

    private LocalDate parseStartDate(String value) {
        if (Fc.isBlank(value)) {
            return null;
        }
        LocalDate date = null;
        try {
            date = LocalDate.parse(value.trim());
        } catch (DateTimeParseException exception) {
            CallcenterAssert.isTrue(false, CallcenterError.Business, "开始日期格式应为 yyyy-MM-dd：" + value);
        }
        return date;
    }

    private String join(List<?> values) {
        return values == null || values.isEmpty() ? null : values.stream()
                .map(String::valueOf)
                .reduce((left, right) -> left + "," + right)
                .orElse(null);
    }

}
