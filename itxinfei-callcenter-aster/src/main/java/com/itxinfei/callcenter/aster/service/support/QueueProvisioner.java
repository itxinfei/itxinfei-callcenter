package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.aster.constants.SkillStrategyEnum;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.QueueMembersDao;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.QueuesDao;
import com.itxinfei.callcenter.aster.dbs.dao.media.CallVoiceFileDao;
import com.itxinfei.callcenter.aster.dbs.entity.asterisk.QueueMembersDO;
import com.itxinfei.callcenter.aster.dbs.entity.asterisk.QueuesDO;
import com.itxinfei.callcenter.aster.dbs.entity.skill.CallSkillGroupDO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.asteriskjava.live.AsteriskServer;
import org.asteriskjava.manager.action.CommandAction;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import cn.hutool.core.thread.ThreadUtil;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.List;
import java.util.Set;

/**
 * 队列下发：把技能组落到 Asterisk realtime 的 `queues` / `queue_members`。
 * <p>
 * Asterisk 通过 realtime 读取队列配置，写完表再发 AMI `queue reload all` 让内存里的队列刷新。
 * AMI 不可用（例如 PBX 还没起来）时只记日志，不回滚数据库：管理员可以在 PBX 就绪后手动重推。
 *
 * @author itxinfei（心飞为你飞）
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

    /**
     * 等待音乐类。镜像里 musiconhold.conf 只启用了 httpMusic，default 段是注释状态，
     * musiconhold 留空时 Asterisk 会去找 default，找不到就是静音排队——之前"排队没声音"就是这条。
     */
    private static final String DEFAULT_MOH_CLASS = "httpMusic";
    /** realtime queues 表里以字符串存开关，Asterisk 只认 yes/no */
    private static final String BOOLEAN_YES = "yes";

    /**
     * 允许下发的等待音乐类，与 musiconhold.conf 里已启用的段一一对应。
     * 空值、历史脏值统一回落 {@link #DEFAULT_MOH_CLASS}，避免非法类名让排队变静音。
     */
    private static final Set<String> ALLOWED_MOH_CLASSES = Set.of("default", "httpMusic");

    /**
     * 服务水平口径（秒）。20 秒接听率是行业默认值，报表统计也用这个口径。
     */
    private static final int SERVICE_LEVEL_SECONDS = 20;

    /**
     * 排队播报间隔（秒）
     */
    private static final int ANNOUNCE_FREQUENCY = 30;

    private final QueuesDao queuesDao;
    private final QueueMembersDao queueMembersDao;
    private final CallVoiceFileDao callVoiceFileDao;
    private final PhysicalNameResolver physicalNameResolver;
    private final ObjectProvider<AsteriskServer> asteriskServerProvider;

    /**
     * 队列成员定义
     *
     * @param extension  Asterisk 物理端点 ID，空值不能进队列
     * @param memberName 显示名
     * @param level      技能等级，1 最高，直接作为 queue_members.penalty
     * @param paused     初始暂停标记：非空闲坐席（离线/小休/话后处理）进队列就先暂停，
     *                   否则重推一次队列会把没签入的坐席重新变成可派单
     */
    public record QueueMemberSpec(String extension, String memberName, Integer level, Boolean paused) {

        public QueueMemberSpec(String extension, String memberName, Integer level) {
            this(extension, memberName, level, Boolean.FALSE);
        }
    }

    /**
     * 解析技能组对应的 Asterisk 物理队列名。
     * <p>
     * 业务表的 queue_name 是租户内逻辑名；默认租户保持历史名，非默认租户加
     * {@code t{tenantCode}_} 前缀，避免两个租户的 sales 互相覆盖。
     */
    public String queueName(CallSkillGroupDO group) {
        return physicalNameResolver.queueName(group.getQueueName(), group.getTenantCode());
    }

    /**
     * 同步队列本身：停用即删队列，启用则新增或更新
     */
    public void syncQueue(CallSkillGroupDO group) {
        if (Fc.isNull(group) || Fc.isBlank(group.getQueueName())) {
            return;
        }
        if (Boolean.FALSE.equals(group.getEnabled())) {
            removeQueue(group.getQueueName(), group.getTenantCode());
            return;
        }
        String queueName = queueName(group);
        // 升级前非默认租户的队列名没有前缀，第一次重推时把旧队列和旧成员一起清掉
        removeLegacyQueue(group.getQueueName(), group.getTenantCode(), queueName);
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
        // 必须开：只有 yes 时 Asterisk 才会在队列接通的那一刻把 MEMBERINTERFACE/MEMBERNAME
        // 写到主叫通道上，转人工才能知道是哪个坐席接的（否则话单 extension、转接记录全空）
        queue.setSetinterfacevar(BOOLEAN_YES);
        // 这四个字段之前一直是 NULL，Asterisk 回落到不存在的 default 音乐类，客户排队全程无声；
        // 现在按技能组配置下发，未配置或脏值仍回落 httpMusic
        queue.setMusiconhold(resolveMohClass(group.getMusiconhold()));
        queue.setServicelevel(SERVICE_LEVEL_SECONDS);
        queue.setAnnouncePosition("yes");
        queue.setAnnounceFrequency(ANNOUNCE_FREQUENCY);
        queue.setAnnounceHoldtime("no");
        queue.setAnnounceToFirstUser("no");
        // maxlen 为空表示不限长度；必须显式写 0，否则旧队列的长度限制会一直留着
        queue.setMaxlen(Fc.isNull(group.getQueueLength()) ? 0 : group.getQueueLength());
        queue.setAnnounce(queueAnnounce(group));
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
     * 解析等待音乐类：空值与不在白名单里的值（含历史脏数据）都回落 {@code httpMusic}。
     */
    private String resolveMohClass(String configured) {
        if (Fc.isBlank(configured)) {
            return DEFAULT_MOH_CLASS;
        }
        String value = configured.trim();
        return ALLOWED_MOH_CLASSES.contains(value) ? value : DEFAULT_MOH_CLASS;
    }

    /**
     * 队列播放的排队音路径。
     * <p>业务表存的是 {@code call_voice_file.id}，Asterisk 只认本地文件，所以转成
     * {@code /data/voice/<fileId>}（不带扩展名）。文件由 {@code scripts/deploy/asterisk/sync-voice.sh}
     * 从后端 {@code /voice/dispatch} 清单拉到 PBX，先拉文件再重推队列。</p>
     * <p>没配排队音时写空串而不是留 NULL——realtime 里空值等于没配，但 NULL 会让旧值继续生效。</p>
     */
    private String queueAnnounce(CallSkillGroupDO group) {
        if (Fc.isNull(group.getQueueVoice())) {
            return "";
        }
        try {
            var voice = callVoiceFileDao.getById(group.getQueueVoice());
            if (voice == null || Fc.isNull(voice.getFileId())) {
                log.warn("技能组 {} 配置了排队音 {}，但语音文件不存在或没有 fileId", group.getName(), group.getQueueVoice());
                return "";
            }
            return "/data/voice/" + voice.getFileId();
        } catch (Exception e) {
            log.warn("读取排队音失败，队列 {} 暂不配 announce：{}", group.getQueueName(), e.getMessage());
            return "";
        }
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
                    .paused(Boolean.TRUE.equals(member.paused()))
                    .ringinuse(Boolean.FALSE)
                    .build();
            queueMembersDao.save(row);
        }
        log.info("队列成员已同步：queue={}, members={}", queueName, members.size());
        reloadQueues();
    }

    /**
     * 按租户删除逻辑队列对应的物理队列，同时清理升级前没有前缀的旧队列。
     */
    public void removeQueue(String queueCode, String tenantCode) {
        if (Fc.isBlank(queueCode)) {
            return;
        }
        String physical = physicalNameResolver.queueName(queueCode.trim(), tenantCode);
        removeQueuePhysical(physical);
        removeLegacyQueue(queueCode.trim(), tenantCode, physical);
        reloadQueues();
    }

    /**
     * 删除物理队列及其成员，不发 reload。
     */
    private void removeQueuePhysical(String queueName) {
        if (Fc.isBlank(queueName)) {
            return;
        }
        queueMembersDao.remove(Wrappers.getQueryWrapper().eq(QueueMembersDO::getQueueName, queueName));
        queuesDao.remove(Wrappers.getQueryWrapper().eq(QueuesDO::getName, queueName));
        log.info("队列已删除：queue={}", queueName);
    }

    /**
     * 清理升级前非默认租户遗留的无前缀队列。只删同租户的，避免误删其他租户资源。
     */
    private void removeLegacyQueue(String queueCode, String tenantCode, String physicalName) {
        if (Fc.isBlank(queueCode) || java.util.Objects.equals(queueCode, physicalName)) {
            return;
        }
        QueuesDO legacy = queuesDao.getById(queueCode);
        if (legacy == null || !java.util.Objects.equals(legacy.getTenantCode(), tenantCode)) {
            return;
        }
        removeQueuePhysical(queueCode);
    }

    /**
     * 让 Asterisk 重新读取队列配置。没有可用的 AMI 连接时只告警，不抛出。
     * <p>
     * 队列配置变更后必须让 PBX 重新加载，否则排队策略形同未生效；PBX 可能正在重启或连接抖动，
     * 因此失败时做有限次短重试，重试仍失败才放弃（配置已落库，下次变更会再次触发）。
     */
    public void reloadQueues() {
        AsteriskServer server = asteriskServerProvider.getIfAvailable();
        if (server == null) {
            log.debug("AsteriskServer 未就绪，跳过 AMI queue reload");
            return;
        }
        int maxAttempts = 3;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                server.getManagerConnection().sendAction(new CommandAction("queue reload all"));
                return;
            } catch (Exception exception) {
                if (attempt >= maxAttempts) {
                    log.warn("AMI queue reload 连续 {} 次失败，队列配置已落库，待 PBX 就绪后重新触发：{}",
                            maxAttempts, exception.getMessage());
                    return;
                }
                // 短退避后重试，避开连接抖动窗口
                ThreadUtil.sleep(500L);
            }
        }
    }
}
