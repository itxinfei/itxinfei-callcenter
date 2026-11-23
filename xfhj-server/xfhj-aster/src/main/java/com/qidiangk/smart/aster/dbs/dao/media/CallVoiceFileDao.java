package com.qidiangk.smart.aster.dbs.dao.media;

import com.qidiangk.smart.aster.constants.VoicePurposeEnum;
import com.qidiangk.smart.aster.dbs.dao.media.mapper.CallVoiceFileMapper;
import com.qidiangk.smart.aster.dbs.entity.media.CallVoiceFileDO;
import com.qidiangk.smart.aster.pojo.vo.media.VoiceFileQueryVO;
import org.springframework.stereotype.Repository;
import top.jpower.core.dbs.dbs.dao.JpowerServiceImpl;
import top.jpower.core.dbs.page.PaginationContext;
import top.jpower.core.dbs.support.Wrappers;
import top.jpower.core.util.rsp.Pg;
import top.jpower.core.util.utils.Fc;

import java.util.List;

/**
 * 语音文件 DAO
 *
 * @author 心飞
 */
@Repository
public class CallVoiceFileDao extends JpowerServiceImpl<CallVoiceFileMapper, CallVoiceFileDO> {

    public Pg<CallVoiceFileDO> page(VoiceFileQueryVO query) {
        return getMapper().pageAs(PaginationContext.page(), Wrappers.getQueryWrapper()
                .like(CallVoiceFileDO::getName, query.getName(), Fc.isNotBlank(query.getName()))
                .eq(CallVoiceFileDO::getPurpose, VoicePurposeEnum.of(query.getPurpose()), !Fc.isNull(query.getPurpose()))
                .eq(CallVoiceFileDO::getEnabled, query.getEnabled(), !Fc.isNull(query.getEnabled()))
                .orderBy(CallVoiceFileDO::getCreateTime, false),
                CallVoiceFileDO.class);
    }

    /**
     * 名称是否已存在；excludeId 用于编辑时排除自身
     */
    public boolean existsName(String name, Long excludeId) {
        var wrapper = Wrappers.getQueryWrapper().eq(CallVoiceFileDO::getName, name);
        if (!Fc.isNull(excludeId)) {
            wrapper.ne(CallVoiceFileDO::getId, excludeId);
        }
        return super.getOne(wrapper) != null;
    }

    /**
     * 按用途取启用中的语音文件；purpose 为空则取全部启用的
     */
    public List<CallVoiceFileDO> listEnabled(Integer purpose) {
        return super.list(Wrappers.getQueryWrapper()
                .eq(CallVoiceFileDO::getEnabled, Boolean.TRUE)
                .eq(CallVoiceFileDO::getPurpose, VoicePurposeEnum.of(purpose), !Fc.isNull(purpose))
                .orderBy(CallVoiceFileDO::getName, true));
    }
}
