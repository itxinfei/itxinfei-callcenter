package com.qidiangk.xfhj.aster.dbs.dao.quality;

import com.qidiangk.xfhj.aster.dbs.dao.quality.mapper.QualitySampleMapper;
import com.qidiangk.xfhj.aster.dbs.entity.quality.QualitySampleDO;
import com.qidiangk.xfhj.platform.dbs.service.JpowerServiceImpl;
import org.springframework.stereotype.Repository;

/**
 * 质检抽检任务 DAO
 *
 * @author 心飞
 */
@Repository
public class QualitySampleDao extends JpowerServiceImpl<QualitySampleMapper, QualitySampleDO> {
}
