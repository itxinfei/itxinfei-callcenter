package com.itxinfei.callcenter.aster.dbs.dao.asterisk;

import com.mybatisflex.core.query.QueryMethods;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.page.PaginationContext;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.mapper.QueuesMapper;
import com.itxinfei.callcenter.aster.dbs.entity.asterisk.QueueMembersDO;
import com.itxinfei.callcenter.aster.dbs.entity.asterisk.QueuesDO;
import com.itxinfei.callcenter.aster.pojo.vo.attend.GroupPageVO;
import com.itxinfei.callcenter.aster.pojo.vo.attend.GroupQueryVO;

import static com.mybatisflex.core.query.QueryMethods.*;
import static com.itxinfei.callcenter.aster.dbs.entity.asterisk.table.QueueMembersDOTableDef.QUEUE_MEMBERS_DO;
import static com.itxinfei.callcenter.aster.dbs.entity.asterisk.table.QueuesDOTableDef.QUEUES_DO;

@Repository
public class QueuesDao extends CallcenterCrudService<QueuesMapper, QueuesDO> {

    public Pg<GroupPageVO> page(GroupQueryVO groupQueryVO) {
        return getMapper().pageAs(PaginationContext.page(), Wrappers.getQueryWrapper()
                .select(QUEUES_DO.DEFAULT_COLUMNS)
                .select(column("q.member_num").as(GroupPageVO::getMemberNum))
                .leftJoin(select(QUEUE_MEMBERS_DO.QUEUE_NAME,
                                QueryMethods.count(QUEUE_MEMBERS_DO.INTERFACE_NAME).as(GroupPageVO::getMemberNum))
                        .from(QUEUE_MEMBERS_DO)
                        .groupBy(QueueMembersDO::getQueueName))
                    .as("q")
                    .on(QUEUE_MEMBERS_DO.as("q").QUEUE_NAME.eq(QUEUES_DO.NAME))
                .eq(QueuesDO::getStrategy, groupQueryVO.getStrategy(), Fc.isNotBlank(groupQueryVO.getStrategy()))
                .like(QueuesDO::getName, groupQueryVO.getName(), Fc.isNotBlank(groupQueryVO.getName()))
                .like(QueuesDO::getShowName, groupQueryVO.getShowName(), Fc.isNotBlank(groupQueryVO.getShowName())), GroupPageVO.class);
    }

}
