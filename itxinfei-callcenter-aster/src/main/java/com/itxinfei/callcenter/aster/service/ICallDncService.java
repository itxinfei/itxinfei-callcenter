package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.dbs.entity.dnc.CallDncDO;
import com.itxinfei.callcenter.aster.pojo.vo.dnc.DncImportResultVO;
import com.itxinfei.callcenter.aster.pojo.vo.dnc.DncImportVO;
import com.itxinfei.callcenter.aster.pojo.vo.dnc.DncQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.dnc.DncVO;
import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.platform.rsp.Pg;

/**
 * 禁呼名单服务
 *
 * @author itxinfei
 */
public interface ICallDncService extends BaseService<CallDncDO> {

    Pg<DncVO> page(DncQueryVO query);

    /** 详情出参只带业务字段，基类内部口径不外泄 */
    DncVO detail(Long id);

    boolean create(CallDncDO dnc);

    boolean updateDnc(CallDncDO dnc);

    boolean delete(Long id);

    boolean changeEnabled(Long id, Boolean enabled);

    /**
     * 号码是否命中禁呼名单（启用中的记录才算命中）
     * <p>入参允许带空格、横线、括号或前导 +，比对前统一转纯数字。
     *
     * @param phone 待校验号码
     * @return true=命中，应拦截
     */
    boolean isBlocked(String phone);

    /**
     * 批量导入禁呼号码：解析并规范化（纯数字、剥 86 前缀），批内与库内去重后入库。
     * <p>来源固定记为「名单导入」，已存在的号码（含停用）直接跳过。</p>
     */
    DncImportResultVO importPhones(DncImportVO request);
}
