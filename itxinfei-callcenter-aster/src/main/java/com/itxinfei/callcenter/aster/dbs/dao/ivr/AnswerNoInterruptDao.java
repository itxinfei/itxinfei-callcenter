package com.itxinfei.callcenter.aster.dbs.dao.ivr;

import com.itxinfei.callcenter.aster.dbs.dao.ivr.mapper.AnswerNoInterruptMapper;
import com.itxinfei.callcenter.aster.dbs.entity.ivr.AnswerNoInterruptDO;
import com.itxinfei.callcenter.aster.pojo.SelectVO;
import com.itxinfei.callcenter.common.enums.YN01Enum;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;

import java.util.List;

/**
 * 不打断词组
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class AnswerNoInterruptDao extends CallcenterCrudService<AnswerNoInterruptMapper, AnswerNoInterruptDO> {

    /**
     * 下拉列表
     */
    public List<SelectVO> select() {
        return super.listAs(Wrappers.getQueryWrapper()
                .select(AnswerNoInterruptDO::getId, AnswerNoInterruptDO::getName)
                .eq(AnswerNoInterruptDO::getEnabled, YN01Enum.Y.getValue()), SelectVO.class);
    }

    public List<AnswerNoInterruptDO> details(List<Long> ids) {
        return super.list(Wrappers.getQueryWrapper()
                .select(AnswerNoInterruptDO::getId, AnswerNoInterruptDO::getWord, AnswerNoInterruptDO::getPrecise)
                .in(AnswerNoInterruptDO::getId, ids));
    }
}
