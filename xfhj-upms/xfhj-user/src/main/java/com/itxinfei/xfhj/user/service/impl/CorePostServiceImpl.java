package com.itxinfei.xfhj.user.service.impl;

import com.mybatisflex.core.util.UpdateEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.itxinfei.xfhj.common.constants.CacheNames;
import com.itxinfei.xfhj.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.xfhj.platform.dbs.support.Wrappers;
import com.itxinfei.xfhj.platform.exception.JpowerError;
import com.itxinfei.xfhj.platform.exception.JpowerAssert;
import com.itxinfei.xfhj.platform.redis.cache.CacheUtil;
import com.itxinfei.xfhj.platform.rsp.Pg;
import com.itxinfei.xfhj.platform.util.Fc;
import com.itxinfei.xfhj.user.dbs.dao.CorePostDao;
import com.itxinfei.xfhj.user.dbs.dao.CoreUserDao;
import com.itxinfei.xfhj.user.dbs.dao.mapper.CorePostMapper;
import com.itxinfei.xfhj.user.dbs.entity.CorePost;
import com.itxinfei.xfhj.user.dbs.entity.CoreUser;
import com.itxinfei.xfhj.user.service.CorePostService;
import com.itxinfei.xfhj.user.pojo.PostSelectVO;
import com.itxinfei.xfhj.user.pojo.PostVO;

import java.util.List;
import java.util.Map;

import static com.itxinfei.xfhj.common.constants.ServiceCodeConstants.CODE_EXIST;

/**
 * @author mr.g
 */
@Service
@RequiredArgsConstructor
public class CorePostServiceImpl extends BaseServiceImpl<CorePostMapper, CorePost> implements CorePostService {

    private final CorePostDao postDao;
    private final CoreUserDao userDao;

    @Override
    public Pg<PostVO> pageVo(Map<String, Object> map) {
        return postDao.pageVO(map);
    }

    @Override
    public boolean deleteInIds(List<Long> ids) {
        if (postDao.removeRealByIds(ids)){
            userDao.update(UpdateEntity.of(CoreUser.class).setPostId(null), Wrappers.getQueryWrapper().in(CoreUser::getPostId, ids));
            CacheUtil.clear(CacheNames.POST_KEY);
            return true;
        }
        return false;
    }

    @Override
    public List<PostSelectVO> listSelect(String name) {
        return postDao.listSelect(name);
    }

    @Override
    public Long createPost(CorePost corePost) {
        JpowerAssert.geZero(postDao.count(Wrappers.getQueryWrapper().eq(CorePost::getCode, corePost.getCode())), JpowerError.Arg, CODE_EXIST);
        postDao.save(corePost);
        return corePost.getId();
    }

    @Override
    public Long editById(CorePost corePost) {
        CorePost post = postDao.getOneByField(CorePost::getCode, corePost.getCode());
        JpowerAssert.notTrue(Fc.notNull(post) && Fc.notEqualsValue(post.getId(),corePost.getId()),JpowerError.Arg,CODE_EXIST);

        if (postDao.updateById(UpdateEntity.ofNotNull(corePost)
                .setDescribe(corePost.getDescribe())
                .setCondition(corePost.getCondition()))) {
            CacheUtil.clear(CacheNames.POST_KEY);
        }
        return corePost.getId();
    }

	@Override
	public boolean enable(Long id, Boolean status) {
		return postDao.updateById(UpdateEntity.ofNotNull(new CorePost()).setId(id).setStatus(status));
	}
}
