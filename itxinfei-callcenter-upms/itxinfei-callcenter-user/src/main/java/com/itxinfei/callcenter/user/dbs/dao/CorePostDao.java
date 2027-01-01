package com.itxinfei.callcenter.user.dbs.dao;

import com.mybatisflex.core.query.QueryMethods;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.common.enums.YN01Enum;
import com.itxinfei.callcenter.platform.dbs.support.BaseDaoWrapper;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.page.PaginationContext;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.user.dbs.dao.mapper.CorePostMapper;
import com.itxinfei.callcenter.user.dbs.entity.CorePost;
import com.itxinfei.callcenter.user.dbs.entity.CoreUser;
import com.itxinfei.callcenter.user.pojo.PostSelectVO;
import com.itxinfei.callcenter.user.pojo.PostVO;

import java.util.List;
import java.util.Map;

import static com.itxinfei.callcenter.user.dbs.entity.table.CorePostTableDef.CORE_POST;

/**
 * 岗位SQL
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CorePostDao extends CallcenterCrudService<CorePostMapper, CorePost> implements BaseDaoWrapper<CorePost> {

    /**
     * 查询分页
     *
     * @author itxinfei（心飞为你飞）
     * @param map 查询条件
     * @return 数据
     **/
    public Pg<PostVO> pageVO(Map<String, Object> map) {
        return getMapper().pageAs(PaginationContext.page(),
                    Wrappers.getQueryWrapper(map)
                            .select(CORE_POST.DEFAULT_COLUMNS)
                            .select(QueryMethods.count(CoreUser::getId).as(PostVO::getUserNum))
                            .leftJoin(CoreUser.class).on(CorePost::getId, CoreUser::getPostId)
                            .groupBy(CorePost::getId)
                            .orderBy(CorePost::getSort).asc(),
                PostVO.class);
    }

    public List<PostSelectVO> listSelect(String name) {
        return super.listAs(Wrappers.getQueryWrapper()
                .select(CorePost::getId, CorePost::getName, CorePost::getCode)
                .eq(CorePost::getStatus, YN01Enum.Y.getValue())
                .like(CorePost::getName, name, Fc.isNoneBlank(name))
                .orderBy(CorePost::getSort, Boolean.TRUE), PostSelectVO.class);
    }
}
