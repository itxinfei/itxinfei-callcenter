package com.itxinfei.xfhj.system.dbs.dao.params;

import org.springframework.stereotype.Repository;
import com.itxinfei.xfhj.platform.dbs.service.JpowerServiceImpl;
import com.itxinfei.xfhj.platform.dbs.support.Wrappers;
import com.itxinfei.xfhj.system.dbs.dao.params.mapper.CoreParamsMapper;
import com.itxinfei.xfhj.system.dbs.entity.params.CoreParam;

/**
 * 参数数据访问对象
 * 
 * @author mr.g
 */
@Repository
public class CoreParamsDao extends JpowerServiceImpl<CoreParamsMapper, CoreParam> {

	/**
	 * 通过Code获取参数值
	 *
	 * @param code 参数编码
	 * @return 参数值
	 */
	public String selectValueByCode(String code) {
		return super.getObjAs(Wrappers.getQueryWrapper().select(CoreParam::getValue).eq(CoreParam::getCode, code), String.class);
	}
}
