package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.dbs.entity.dnc.CallDncDO;
import com.itxinfei.callcenter.aster.dbs.entity.dnc.CallDncOverrideDO;
import com.itxinfei.callcenter.aster.pojo.dto.DncCheckResult;
import com.itxinfei.callcenter.aster.pojo.vo.dnc.DncImportResultVO;
import com.itxinfei.callcenter.aster.pojo.vo.dnc.DncImportVO;
import com.itxinfei.callcenter.aster.pojo.vo.dnc.DncOverrideQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.dnc.DncOverrideVO;
import com.itxinfei.callcenter.aster.pojo.vo.dnc.DncQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.dnc.DncVO;
import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.platform.rsp.Pg;

/**
 * 禁呼名单服务
 *
 * @author itxinfei（心飞为你飞）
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
     * 外呼发起前的三层判定（C2）：人工覆盖 &gt; 全局名单 &gt; 租户名单。
     * <p>与 {@link #isBlocked(String)} 的区别：本方法会应用「人工覆盖」，且返回命中层级供拦截记录使用；
     * 单次生效的覆盖在放行/拉黑后即被消费。</p>
     *
     * @param phone      待校验号码（原始写法）
     * @param tenantCode 租户编码，可为空（按全局名单判定）
     */
    DncCheckResult check(String phone, String tenantCode);

    /**
     * 批量导入禁呼号码：解析并规范化（纯数字、剥 86 前缀），批内与库内去重后入库。
     * <p>来源固定记为「名单导入」，已存在的号码（含停用）直接跳过。</p>
     */
    DncImportResultVO importPhones(DncImportVO request);

    /**
     * 人工覆盖分页（管理端）：当前租户的覆盖记录，按创建时间倒序；
     * 「单次」被命中消费后是逻辑删除，不在列表出现。
     */
    Pg<DncOverrideVO> overridePage(DncOverrideQueryVO query);

    /** 覆盖详情：只带业务字段 */
    DncOverrideVO overrideDetail(Long id);

    /**
     * 新增覆盖：号码归一化，模式/效力做白名单校验，失效时间由效力推导（前端不传）。
     *
     * @param override 覆盖记录（phone、mode、effect）
     */
    boolean createOverride(CallDncOverrideDO override);

    /** 编辑覆盖：只改号码/模式/效力与推导出的失效时间 */
    boolean updateOverride(CallDncOverrideDO override);

    /** 删除覆盖：逻辑删除，保留痕迹 */
    boolean deleteOverride(Long id);
}
