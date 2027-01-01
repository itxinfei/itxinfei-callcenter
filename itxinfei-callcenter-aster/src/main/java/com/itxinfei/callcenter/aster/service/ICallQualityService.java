package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.dbs.entity.quality.QualityInspectDO;
import com.itxinfei.callcenter.aster.dbs.entity.quality.QualitySettingDO;
import com.itxinfei.callcenter.aster.pojo.vo.quality.QualityInspectQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.quality.QualityInspectVO;
import com.itxinfei.callcenter.aster.pojo.vo.quality.QualitySettingVO;
import com.itxinfei.callcenter.aster.pojo.vo.quality.QualitySummaryVO;
import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.platform.rsp.Pg;

/**
 * 录音质检 Service
 *
 * @author itxinfei（心飞为你飞）
 */
public interface ICallQualityService extends BaseService<QualityInspectDO> {

    Pg<QualityInspectVO> page(QualityInspectQueryVO query);

    QualityInspectVO detail(Long id);

    /** 质检汇总：时间区间内总量、等级分布、五项均分、质检人工作量 */
    QualitySummaryVO summary(String beginTime, String endTime);

    /** 新建质检：校验通话存在、一条通话只允许一条有效质检，并按 5 项得分算总分与等级 */
    boolean create(QualityInspectDO inspect);

    boolean update(QualityInspectDO inspect);

    boolean delete(Long id);

    /**
     * 读当前租户的质检设置；从未配置过时返回一份内置默认值，前端表单可直接展示
     *
     * @return 质检设置
     **/
    QualitySettingVO getSetting();

    /**
     * 保存质检设置：换模型、开关自动质检、改署名与评分要求都走这里
     *
     * @param setting 设置内容
     * @return 是否成功
     **/
    boolean saveSetting(QualitySettingDO setting);

    /**
     * 对指定通话做一次 AI 质检（后台手动触发），返回落库后的质检记录
     *
     * @param callId 通话记录ID
     * @return 质检记录
     **/
    QualityInspectVO autoInspect(Long callId);

    /**
     * 挂断后按设置自动质检；不满足条件（未开启/时长不够/模型未配/无对话文本/已质检）直接跳过，不抛异常
     *
     * @param call 通话记录
     **/
    void triggerAutoInspect(CallInfoDO call);

    /**
     * 按当前评分规则把总分换算为等级（1优秀/2合格/3待改进），供申诉改判等场景复用同一口径
     *
     * @param total 总分
     * @return 等级
     **/
    int levelOfScore(int total);
}
