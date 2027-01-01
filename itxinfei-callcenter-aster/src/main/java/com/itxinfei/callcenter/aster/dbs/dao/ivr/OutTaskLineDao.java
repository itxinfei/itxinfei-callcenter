package com.itxinfei.callcenter.aster.dbs.dao.ivr;

import com.itxinfei.callcenter.aster.dbs.dao.ivr.mapper.OutTaskLineMapper;
import com.itxinfei.callcenter.aster.dbs.entity.ivr.OutTaskLineDO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 外呼任务-线路池 DAO
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class OutTaskLineDao extends CallcenterCrudService<OutTaskLineMapper, OutTaskLineDO> {

    /**
     * 按任务取线路池，顺序固定为 id 升序（保存时的配置顺序），调度器按此顺序轮换。
     */
    public List<String> listLineIds(Long taskId) {
        return super.list(Wrappers.getQueryWrapper()
                        .eq(OutTaskLineDO::getTaskId, taskId)
                        .orderBy(OutTaskLineDO::getId, true))
                .stream()
                .map(OutTaskLineDO::getLineId)
                .toList();
    }

    /**
     * 批量取多个任务的线路池，避免列表页逐行查库。
     */
    public Map<Long, List<String>> mapLineIds(List<Long> taskIds) {
        if (taskIds == null || taskIds.isEmpty()) {
            return new HashMap<>();
        }
        Map<Long, List<String>> result = new HashMap<>();
        for (OutTaskLineDO line : super.list(Wrappers.getQueryWrapper()
                .in(OutTaskLineDO::getTaskId, taskIds)
                .orderBy(OutTaskLineDO::getId, true))) {
            result.computeIfAbsent(line.getTaskId(), id -> new ArrayList<>()).add(line.getLineId());
        }
        return result;
    }

    /**
     * 批量取多个任务的线路并发上限，key=lineId，避免列表页逐行查库。
     * <p>只返回配了上限的线路，未配的按「不限」处理。</p>
     */
    public Map<Long, Map<String, Integer>> mapMaxConcurrent(List<Long> taskIds) {
        if (taskIds == null || taskIds.isEmpty()) {
            return new HashMap<>();
        }
        Map<Long, Map<String, Integer>> result = new HashMap<>();
        for (OutTaskLineDO line : super.list(Wrappers.getQueryWrapper()
                .in(OutTaskLineDO::getTaskId, taskIds)
                .isNotNull(OutTaskLineDO::getMaxConcurrent)
                .orderBy(OutTaskLineDO::getId, true))) {
            result.computeIfAbsent(line.getTaskId(), id -> new HashMap<>())
                    .put(line.getLineId(), line.getMaxConcurrent());
        }
        return result;
    }

    /**
     * 清空任务的线路池，保存任务时先删后插。
     */
    public void removeByTask(Long taskId) {
        super.remove(Wrappers.getQueryWrapper().eq(OutTaskLineDO::getTaskId, taskId));
    }

    /**
     * 重建任务的线路池。lineIds 必须已去重且非空，所有线路并发不限。
     */
    public void saveLines(Long taskId, List<String> lineIds) {
        saveLines(taskId, lineIds, Map.of());
    }

    /**
     * 重建任务的线路池，并写入每条线路的并发上限（map 里没有的视为不限）。
     */
    public void saveLines(Long taskId, List<String> lineIds, Map<String, Integer> maxConcurrent) {
        removeByTask(taskId);
        Map<String, Integer> limits = maxConcurrent == null ? Map.of() : maxConcurrent;
        for (String lineId : lineIds) {
            Integer limit = limits.get(lineId);
            super.save(new OutTaskLineDO().setTaskId(taskId).setLineId(lineId)
                    .setMaxConcurrent(limit));
        }
    }
}
