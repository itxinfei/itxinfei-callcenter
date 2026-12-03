package com.itxinfei.xfhj.aster.dbs.dao.quality;

import com.itxinfei.xfhj.aster.dbs.dao.quality.mapper.QualitySampleMapper;
import com.itxinfei.xfhj.aster.dbs.entity.quality.QualitySampleDO;
import com.itxinfei.xfhj.platform.dbs.service.JpowerServiceImpl;
import org.springframework.stereotype.Repository;

/**
 * 质检抽检任务 DAO
 *
 * @author 心飞
 */
@Repository
public class QualitySampleDao extends JpowerServiceImpl<QualitySampleMapper, QualitySampleDO> {
}
