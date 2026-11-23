package com.qidiangk.smart.aster.service.support;

import com.qidiangk.smart.aster.constants.SkillStrategyEnum;
import com.qidiangk.smart.aster.dbs.dao.asterisk.QueueMembersDao;
import com.qidiangk.smart.aster.dbs.dao.asterisk.QueuesDao;
import com.qidiangk.smart.aster.dbs.entity.asterisk.QueueMembersDO;
import com.qidiangk.smart.aster.dbs.entity.asterisk.QueuesDO;
import com.qidiangk.smart.aster.dbs.entity.skill.CallSkillGroupDO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.asteriskjava.live.AsteriskServer;
import org.asteriskjava.manager.action.CommandAction;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import top.jpower.core.dbs.support.Wrappers;
import top.jpower.core.util.utils.Fc;

import java.util.List;

/**
 * 队列下发：把技能组落到 Asterisk realtime 的 `queues` / `queue_members`。
 * <p>
 * Asterisk 通过 realtime 读取队列配置，写完表再发 AMI `queue reload all` 让内存里的队列刷新。
 * AMI 不可用（例如 PBX 还没起来）时只记日志，不回滚数据库：管理员可以在 PBX 就绪后手动重推。
 *
 * @author 心飞
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class QueueProvisioner {

    /**
     * 单个成员振铃时长（秒）。太长会让排队用户误以为无人接听
     */
    private static final int MEMBER_RING_TIMEOUT = 30;

    /**
     * 无人应答时整轮重试次数
     */
    private static final int DEFAULT_RETRY = 1;

    private final QueuesDao queuesDao;
    private final QueueMembersDao queueMembersDao;
    private final ObjectProvider<AsteriskServer> asteriskServerProvider;

    /**
     * 队列成员定义
     *
     * @param extension  Asterisk 物理端点 ID，空值不能进队列
     * @param memberName 显示名
     * @param level      技能等级，1 最高，直接作为 queue_members.penalty
     */
    public record QueueMemberSpec(String extension, String memberName, Integer level) {
    }

    /**
     * 同步队列本身：停用即删队列，启用则新增或更新
     */
    public void syncQueue(CallSkillGroupDO group) {
        if (Fc.isNull(group) || Fc.isBlank(group.getQueueName())) {
            return;
        }
        if (Boolean.FALSE.equals(group.getEnabled())) {
            removeQueue(group.getQueueName());
            return;
        }
        String queueName = group.getQueueName();
        QueuesDO existing = queuesDao.getById(queueName);
        QueuesDO queue = existing == null ? new QueuesDO() : existing;
        queue.setName(queueName);
        queue.setTenantCode(group.getTenantCode());
        queue.setShowName(Fc.isBlank(group.getName()) ? queueName : group.getName());
        SkillStrategyEnum strategy = Fc.isNull(group.getStrategyType()) ? SkillStrategyEnum.RANDOM : group.getStrategyType();
        queue.setStrategy(strategy.asteriskStrategy());
        // 业务里的 timeOut 是成员振铃/排队等待秒数；为空时沿用 30 秒默认值
        queue.setTimeout(Fc.isNull(group.getTimeOut()) ? MEMBER_RING_TIMEOUT : group.getTimeOut());
        queue.setRetry(DEFAULT_RETRY);
        queue.setWrapuptime(0);
        queue.setRinginuse(Boolean.FALSE);
        // maxlen 为空表示不限长度；必须显式写 0，否则旧队列的长度限制会一直留着
        queue.setMaxlen(Fc.isNull(group.getQueueLength()) ? 0 : group.getQueueLength());
        if (existing == null) {
            queuesDao.save(queue);
            log.info("队列已创建：queue={}, showName={}, strategy={}", queueName, queue.getShowName(), queue.getStrategy());
        } else {
            queuesDao.update(queue, Wrappers.getQueryWrapper().eq(QueuesDO::getName, queueName));
            log.info("队列已更新：queue={}, strategy={}", queueName, queue.getStrategy());
        }
        // 通用 update 不写继承的 tenant_code，这里显式落一次，保证跨租户代维时归属正确
        if (Fc.isNotBlank(group.getTenantCode())) {
            queuesDao.getMapper().updateTenantCode(queueName, group.getTenantCode());
        }
        reloadQueues();
    }

    /**
     * 全量重写队列成员。调用方需保证 queueName 对应的队列已存在。
     */
    public void syncMembers(String queueName, List<QueueMemberSpec> members) {
        if (Fc.isBlank(queueName) || queuesDao.getById(queueName) == null) {
            return;
        }
        queueMembersDao.remove(Wrappers.getQueryWrapper().eq(QueueMembersDO::getQueueName, queueName));
        for (QueueMemberSpec member : members) {
            if (Fc.isBlank(member.extension())) {
                continue;
            }
            String interfaceName = "PJSIP/" + member.extension().trim();
            QueueMembersDO row = QueueMembersDO.builder()
                    .queueName(queueName)
                    .interfaceName(interfaceName)
                    .membername(Fc.isBlank(member.memberName()) ? member.extension() : member.memberName())
                    .stateInterface(interfaceName)
                    .penalty(Fc.isNull(member.level()) ? 1 : member.level())
                    .paused(Boolean.FALSE)
                    .ringinuse(Boolean.FALSE)
                    .build();
            queueMembersDao.save(row);
        }
        log.info("队列成员已同步：queue={}, members={}", queueName, members.size());
        reloadQueues();
    }

    public void removeQueue(String queueName) {
        if (Fc.isBlank(queueName)) {
            return;
        }
        queueMembersDao.remove(Wrappers.getQueryWrapper().eq(QueueMembersDO::getQueueName, queueName));
        queuesDao.remove(Wrappers.getQueryWrapper().eq(QueuesDO::getName, queueName));
        log.info("队列已删除：queue={}", queueName);
        reloadQueues();
    }

    /**
     * 让 Asterisk 重新读取队列配置。没有可用的 AMI 连接时只告警，不抛出。
     */
    public void reloadQueues() {
        AsteriskServer server = asteriskServerProvider.getIfAvailable();
        if (server == null) {
            log.debug("AsteriskServer 未就绪，跳过 AMI queue reload");
            return;
        }
        try {
            server.getManagerConnection().sendAction(new CommandAction("queue reload all"));
        } catch (Exception exception) {
            log.warn("AMI queue reload 失败，队列配置已落库，待 PBX 就绪后重推：{}", exception.getMessage());
        }
    }
}
