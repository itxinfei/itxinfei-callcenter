package com.itxinfei.callcenter.aster.dbs.dao.asterisk;

import com.mybatisflex.core.update.UpdateWrapper;
import com.itxinfei.callcenter.aster.pojo.vo.attend.GroupAttendStatusVO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.mapper.QueueMembersMapper;
import com.itxinfei.callcenter.aster.dbs.entity.asterisk.QueueMembersDO;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.Collection;
import java.util.List;

@Repository
public class QueueMembersDao extends CallcenterCrudService<QueueMembersMapper, QueueMembersDO> {

    /**
     * 更新队列成员暂停状态
     *
     * @param groupAttendStatusVO
     * @return
     */
    public Boolean updatePaused(GroupAttendStatusVO groupAttendStatusVO) {
        return super.update(UpdateWrapper.of(QueueMembersDO.class).set(QueueMembersDO::getPaused, groupAttendStatusVO.getPaused()).toEntity(),
                Wrappers.getQueryWrapper()
                        .eq(QueueMembersDO::getQueueName, groupAttendStatusVO.getGroupName(), Fc.isNotBlank(groupAttendStatusVO.getGroupName()))
                        .eq(QueueMembersDO::getMembername, groupAttendStatusVO.getMembername()));
    }

    /**
     * 按成员接口批量置暂停。
     * <p>Asterisk realtime 队列成员是实时读表的（实测改库后 {@code queue show} 立即显示
     * {@code paused}），所以这里改表即生效，不需要发 AMI 或 reload。</p>
     *
     * @param paused     是否暂停
     * @param interfaces 成员接口，形如 {@code PJSIP/1001}
     * @return 是否更新成功；接口不在任何队列里时返回 false
     */
    public boolean setPausedByInterfaces(Boolean paused, Collection<String> interfaces) {
        if (paused == null || interfaces == null || interfaces.isEmpty()) {
            return false;
        }
        return Boolean.TRUE.equals(super.update(UpdateWrapper.of(QueueMembersDO.class)
                .set(QueueMembersDO::getPaused, paused).toEntity(),
                Wrappers.getQueryWrapper().in(QueueMembersDO::getInterfaceName, interfaces)));
    }

    /**
     * 查成员接口在哪些队列里，key 为 interface。
     * 状态联动只需要知道自己挂在哪几个队列，不关心队列名。
     */
    public List<QueueMembersDO> listByInterfaces(Collection<String> interfaces) {
        if (interfaces == null || interfaces.isEmpty()) {
            return List.of();
        }
        return super.list(Wrappers.getQueryWrapper().in(QueueMembersDO::getInterfaceName, interfaces));
    }
}
