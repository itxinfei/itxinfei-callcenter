package com.qidiangk.xfhj.aster.dbs.dao.ivr;

import com.qidiangk.xfhj.aster.dbs.dao.ivr.mapper.OutTaskLineMapper;
import com.qidiangk.xfhj.aster.dbs.entity.ivr.OutTaskLineDO;
import org.springframework.stereotype.Repository;
import com.qidiangk.xfhj.platform.dbs.service.JpowerServiceImpl;
import com.qidiangk.xfhj.platform.dbs.support.Wrappers;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 外呼任务-线路池 DAO
 *
 * @author 心飞
 */
@Repository
public class OutTaskLineDao extends JpowerServiceImpl<OutTaskLineMapper, OutTaskLineDO> {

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
     * 清空任务的线路池，保存任务时先删后插。
     */
    public void removeByTask(Long taskId) {
        super.remove(Wrappers.getQueryWrapper().eq(OutTaskLineDO::getTaskId, taskId));
    }

    /**
     * 重建任务的线路池。lineIds 必须已去重且非空。
     */
    public void saveLines(Long taskId, List<String> lineIds) {
        removeByTask(taskId);
        for (String lineId : lineIds) {
            super.save(new OutTaskLineDO().setTaskId(taskId).setLineId(lineId));
        }
    }
}
