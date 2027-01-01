package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.aster.dbs.dao.tts.mapper.TtsPregenItemMapper;
import com.itxinfei.callcenter.aster.dbs.dao.tts.mapper.TtsPregenTaskMapper;
import com.itxinfei.callcenter.aster.dbs.entity.media.CallVoiceFileDO;
import com.itxinfei.callcenter.aster.dbs.entity.tts.TtsPregenItemDO;
import com.itxinfei.callcenter.aster.dbs.entity.tts.TtsPregenTaskDO;
import com.itxinfei.callcenter.aster.pojo.vo.tts.TtsPregenTaskVO;
import com.itxinfei.callcenter.aster.pojo.vo.tts.TtsPregenVO;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.util.Fc;
import com.mybatisflex.core.query.QueryWrapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.event.EventListener;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * TTS 预生成批次服务：批量提交只落库即返回任务ID，合成在独立线程池里逐条执行；
 * 明细级状态机支撑进度查询、失败重试与进程重启恢复。
 *
 * <p>状态口径：</p>
 * <ul>
 *   <li>批次：0-待处理，1-执行中，2-已完成（有失败条目也算完成，看 failedCount）</li>
 *   <li>明细：0-待处理，1-执行中，2-成功，3-失败</li>
 * </ul>
 *
 * <p>并发靠数据库乐观抢占（{@code UPDATE ... WHERE status = ...}）而不是 JVM 锁，
 * 这样多实例部署或重启恢复都不会重复合成同一条。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Service
public class TtsPregenTaskService {

    /** 与 {@link TtsPregenService} 的单批上限保持一致 */
    private static final int MAX_BATCH_SIZE = 20;

    /** 失败原因入库上限，表字段 varchar(500) */
    private static final int MAX_ERROR_LENGTH = 500;

    private final TtsPregenTaskMapper taskMapper;
    private final TtsPregenItemMapper itemMapper;
    private final TtsPregenService ttsPregenService;
    private final ThreadPoolTaskExecutor ttsPregenExecutor;

    public TtsPregenTaskService(TtsPregenTaskMapper taskMapper, TtsPregenItemMapper itemMapper,
                                TtsPregenService ttsPregenService,
                                @Qualifier("ttsPregenExecutor") ThreadPoolTaskExecutor ttsPregenExecutor) {
        this.taskMapper = taskMapper;
        this.itemMapper = itemMapper;
        this.ttsPregenService = ttsPregenService;
        this.ttsPregenExecutor = ttsPregenExecutor;
    }

    /**
     * 提交批量预生成：仅落库并异步触发，立即返回批次ID给前端轮询进度。
     *
     * @return 批次ID
     */
    public Long submit(List<TtsPregenVO> items, Long operator) {
        // D-T12-02：入参/业务校验统一 CallcenterException（Business=300），不再落 500「系统繁忙」
        CallcenterAssert.isTrue(items != null && !items.isEmpty(), CallcenterError.Business, "批量合成不能为空");
        CallcenterAssert.isTrue(items.size() <= MAX_BATCH_SIZE,
                CallcenterError.Business, "一次最多批量合成 " + MAX_BATCH_SIZE + " 条");

        // 租户必须显式写入：mybatis-flex 仅在实体字段为空时自动填充，历史批次（tenant_code 为 NULL）
        // 已被证明会在查询侧被租户条件过滤掉，导致批次不可见（D-T5-02）
        String tenantCode = TenantScope.current();

        TtsPregenTaskDO task = new TtsPregenTaskDO();
        task.setTotalCount(items.size());
        task.setSuccessCount(0);
        task.setFailedCount(0);
        task.setStatus(0);
        task.setOperator(operator);
        task.setTenantCode(tenantCode);
        taskMapper.insert(task);

        for (int i = 0; i < items.size(); i++) {
            TtsPregenVO vo = items.get(i);
            TtsPregenItemDO item = new TtsPregenItemDO();
            item.setTaskId(task.getId());
            item.setSeq(i + 1);
            item.setContent(vo.getText() == null ? "" : vo.getText().trim());
            item.setName(Fc.isBlank(vo.getName()) ? null : vo.getName().trim());
            item.setPurpose(vo.getPurpose() == null ? 0 : vo.getPurpose());
            item.setModel(Fc.isBlank(vo.getModel()) ? null : vo.getModel().trim());
            item.setVoice(Fc.isBlank(vo.getVoice()) ? null : vo.getVoice().trim());
            item.setSampleRate(vo.getSampleRate() == null ? 8000 : vo.getSampleRate());
            item.setStatus(0);
            item.setRetryCount(0);
            item.setTenantCode(tenantCode);
            itemMapper.insert(item);
        }
        log.info("[TTS预生成] 批次已创建：taskId={}, count={}, operator={}", task.getId(), items.size(), operator);
        trigger(task.getId());
        return task.getId();
    }

    /**
     * 批次进度查询：批次头 + 按序号排列的明细。
     */
    public TtsPregenTaskVO getTask(Long taskId) {
        TtsPregenTaskDO task = taskMapper.selectOneById(taskId);
        CallcenterAssert.notNull(task, CallcenterError.Business, "批次不存在");
        List<TtsPregenItemDO> items = itemMapper.selectListByQuery(QueryWrapper.create()
                .where(TtsPregenItemDO::getTaskId).eq(taskId)
                .orderBy(TtsPregenItemDO::getSeq).asc());

        TtsPregenTaskVO vo = new TtsPregenTaskVO();
        vo.setId(task.getId());
        vo.setStatus(task.getStatus());
        vo.setTotalCount(task.getTotalCount());
        vo.setSuccessCount(task.getSuccessCount());
        vo.setFailedCount(task.getFailedCount());

        List<TtsPregenTaskVO.Item> rows = new ArrayList<>(items.size());
        for (TtsPregenItemDO item : items) {
            TtsPregenTaskVO.Item row = new TtsPregenTaskVO.Item();
            row.setSeq(item.getSeq());
            row.setContent(item.getContent());
            row.setName(item.getName());
            row.setStatus(item.getStatus());
            row.setVoiceName(item.getVoiceName());
            row.setErrorMessage(item.getErrorMessage());
            row.setRetryCount(item.getRetryCount());
            rows.add(row);
        }
        vo.setItems(rows);
        return vo;
    }

    /**
     * 重试批次内全部失败条目：只把失败项放回待处理并累加计数，已成功的不动。
     */
    public void retryFailed(Long taskId, Long operator) {
        TtsPregenTaskDO task = taskMapper.selectOneById(taskId);
        CallcenterAssert.notNull(task, CallcenterError.Business, "批次不存在");
        CallcenterAssert.isTrue(task.getStatus() == null || task.getStatus() != 1,
                CallcenterError.Business, "批次正在执行中，不能重试");
        int reset = itemMapper.resetFailedForRetry(taskId);
        if (reset == 0) {
            log.info("[TTS预生成] 没有可重试的失败条目：taskId={}", taskId);
            return;
        }
        // 先回到待处理并清掉失败计数，执行器会边跑边刷新真实进度
        taskMapper.refreshStats(taskId, 0, task.getSuccessCount(), 0);
        log.info("[TTS预生成] 重试失败项：taskId={}, count={}, operator={}", taskId, reset, operator);
        trigger(taskId);
    }

    /**
     * 进程启动时恢复上次没跑完的批次：中断时会执行中的明细放回待处理，再重新触发。
     * 明细级乐观抢占保证即使旧实例还活着也不会重复合成。
     */
    @EventListener(ApplicationReadyEvent.class)
    public void recoverOnStartup() {
        List<TtsPregenTaskDO> running = taskMapper.selectListByQuery(QueryWrapper.create()
                .where(TtsPregenTaskDO::getStatus).eq(1));
        for (TtsPregenTaskDO task : running) {
            itemMapper.resetRunning(task.getId());
            log.warn("[TTS预生成] 重启恢复未完成任务：taskId={}", task.getId());
            trigger(task.getId());
        }
    }

    /**
     * 执行批次：抢到任务后逐条处理，每条完成后刷新汇总，让前端能看到中间进度。
     */
    public void execute(Long taskId) {
        if (taskMapper.claim(taskId) == 0) {
            log.warn("[TTS预生成] 批次已被其它执行者接管，跳过：taskId={}", taskId);
            return;
        }
        try {
            TtsPregenTaskDO task = taskMapper.selectOneById(taskId);
            Long operator = task == null ? null : task.getOperator();
            List<TtsPregenItemDO> items = itemMapper.selectListByQuery(QueryWrapper.create()
                    .where(TtsPregenItemDO::getTaskId).eq(taskId)
                    .orderBy(TtsPregenItemDO::getSeq).asc());
            for (TtsPregenItemDO item : items) {
                runItem(item, operator);
                refreshTask(taskId);
            }
        } catch (Exception exception) {
            log.error("[TTS预生成] 批次执行异常，等待重启恢复：taskId={}", taskId, exception);
            refreshTask(taskId);
        }
    }

    private void runItem(TtsPregenItemDO item, Long operator) {
        if (itemMapper.claim(item.getId()) == 0) {
            return;
        }
        try {
            TtsPregenVO vo = new TtsPregenVO();
            vo.setText(item.getContent());
            vo.setName(item.getName());
            vo.setPurpose(item.getPurpose());
            vo.setModel(item.getModel());
            vo.setVoice(item.getVoice());
            vo.setSampleRate(item.getSampleRate());
            CallVoiceFileDO voiceFile = ttsPregenService.pregenerate(vo, operator, item.getSeq());
            item.setStatus(2);
            item.setVoiceFileId(voiceFile.getId());
            item.setVoiceName(voiceFile.getName());
            item.setErrorMessage("");
        } catch (Exception exception) {
            log.warn("[TTS预生成] 条目失败：taskId={}, seq={}, error={}",
                    item.getTaskId(), item.getSeq(), exception.getMessage());
            item.setStatus(3);
            item.setErrorMessage(truncate(exception.getMessage()));
        }
        itemMapper.update(item);
    }

    private void refreshTask(Long taskId) {
        List<TtsPregenItemDO> items = itemMapper.selectListByQuery(QueryWrapper.create()
                .where(TtsPregenItemDO::getTaskId).eq(taskId));
        int success = 0;
        int failed = 0;
        int unfinished = 0;
        for (TtsPregenItemDO item : items) {
            Integer status = item.getStatus();
            if (status != null && status == 2) {
                success++;
            } else if (status != null && status == 3) {
                failed++;
            } else {
                unfinished++;
            }
        }
        taskMapper.refreshStats(taskId, unfinished == 0 ? 2 : 1, success, failed);
    }

    private void trigger(Long taskId) {
        try {
            ttsPregenExecutor.execute(() -> execute(taskId));
        } catch (Exception exception) {
            log.warn("[TTS预生成] 线程池繁忙提交被拒，任务留库待恢复：taskId={}, reason={}",
                    taskId, exception.getMessage());
        }
    }

    private String truncate(String message) {
        if (message == null) {
            return "";
        }
        return message.length() <= MAX_ERROR_LENGTH ? message : message.substring(0, MAX_ERROR_LENGTH);
    }
}
