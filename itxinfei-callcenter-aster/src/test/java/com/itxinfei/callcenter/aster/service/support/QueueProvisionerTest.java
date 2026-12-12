package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.aster.dbs.dao.asterisk.QueueMembersDao;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.QueuesDao;
import com.itxinfei.callcenter.aster.dbs.dao.media.CallVoiceFileDao;
import com.itxinfei.callcenter.aster.dbs.entity.asterisk.QueuesDO;
import com.itxinfei.callcenter.aster.dbs.entity.skill.CallSkillGroupDO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.asteriskjava.live.AsteriskServer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 等待音乐下发：技能组 musiconhold → Asterisk realtime {@code queues.musiconhold}。
 *
 * <p>钉住的口径：未配置回落 httpMusic（历史上这几个字段是 NULL，Asterisk 会去找不存在的
 * default 类，客户排队全程无声）；配置了合法类名按配置下发；历史脏值同样回落，不让队列静音。</p>
 */
@ExtendWith(MockitoExtension.class)
class QueueProvisionerTest {

    @Mock
    private QueuesDao queuesDao;
    @Mock
    private QueueMembersDao queueMembersDao;
    @Mock
    private CallVoiceFileDao callVoiceFileDao;
    @Mock
    private ObjectProvider<AsteriskServer> asteriskServerProvider;

    private QueueProvisioner provisioner;

    @BeforeEach
    void setUp() {
        provisioner = new QueueProvisioner(queuesDao, queueMembersDao, callVoiceFileDao,
                new PhysicalNameResolver(), asteriskServerProvider);
        when(asteriskServerProvider.getIfAvailable()).thenReturn(null);
        // 新队列：查不到旧记录，走 save 分支
        when(queuesDao.getById(anyString())).thenReturn(null);
    }

    @Test
    void blankMusiconholdFallsBackToHttpMusic() {
        assertSavedMoh(null, "httpMusic");
        assertSavedMoh("   ", "httpMusic");
    }

    @Test
    void configuredClassIsApplied() {
        assertSavedMoh("default", "default");
        assertSavedMoh("httpMusic", "httpMusic");
        // 两端空白要裁掉，否则 Asterisk 认不出类名
        assertSavedMoh("  default  ", "default");
    }

    @Test
    void illegalValueFallsBackToHttpMusic() {
        assertSavedMoh("notExist", "httpMusic");
        assertSavedMoh("default,httpMusic", "httpMusic");
    }

    /** 已存在队列走 update 分支时，同样按配置下发，不能只对新队列生效 */
    @Test
    void existingQueueUpdateAppliesConfiguredMoh() {
        when(queuesDao.getById(anyString())).thenReturn(new QueuesDO());
        CallSkillGroupDO group = group("default");

        provisioner.syncQueue(group);

        ArgumentCaptor<QueuesDO> captor = ArgumentCaptor.forClass(QueuesDO.class);
        verify(queuesDao).update(captor.capture(), any(com.mybatisflex.core.query.QueryWrapper.class));
        assertEquals("default", captor.getValue().getMusiconhold());
    }

    private void assertSavedMoh(String configured, String expected) {
        provisioner.syncQueue(group(configured));
        ArgumentCaptor<QueuesDO> captor = ArgumentCaptor.forClass(QueuesDO.class);
        // 同一用例会连查多个入参，只认最后一次 save 的值
        verify(queuesDao, org.mockito.Mockito.atLeastOnce()).save(captor.capture());
        assertEquals(expected, captor.getValue().getMusiconhold());
    }

    private CallSkillGroupDO group(String musiconhold) {
        return new CallSkillGroupDO()
                .setName("销售组")
                .setQueueName("xf_sales")
                .setEnabled(Boolean.TRUE)
                .setMusiconhold(musiconhold);
    }
}
