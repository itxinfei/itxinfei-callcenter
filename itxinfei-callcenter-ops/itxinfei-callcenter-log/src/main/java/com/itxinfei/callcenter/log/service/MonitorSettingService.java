package com.itxinfei.callcenter.log.service;

import com.alibaba.fastjson2.JSONArray;
import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.log.dbs.entity.LogMonitorParam;
import com.itxinfei.callcenter.log.dbs.entity.LogMonitorSetting;
import com.itxinfei.callcenter.log.pojo.vo.MonitorSettingVO;

import java.util.List;
import java.util.Map;

/**
 * @author itxinfei（心飞为你飞）
 */
public interface MonitorSettingService extends BaseService<LogMonitorSetting> {

    /**
     * 保存设置
     * @author itxinfei（心飞为你飞）
     * @param setting
     * @return boolean
     */
    @Override
    boolean save(LogMonitorSetting setting);

    /**
     * 保存请求参数
     * @author itxinfei（心飞为你飞）
     * @param server
     * @param path
     * @param method
     * @param settingParams
     * @return java.lang.Boolean
     */
    Boolean saveParams(String server, String path, String method, List<LogMonitorParam> settingParams);

    /**
     * 删除不存在的配置
     * @author itxinfei（心飞为你飞）
     * @param server
     * @param restFulInfo
     * @param restFulTags
     * @return void
     */
    void deleteSetting(String server, Map<String, Object> restFulInfo, JSONArray restFulTags);

    /**
     * 获取一个地址配置
     * @author itxinfei（心飞为你飞）
     * @param name
     * @param tags
     * @param url
     * @param method
     * @return boolean
     */
    LogMonitorSetting getSetting(String name, List<String> tags, String url, String method);

    /**
     * 获取一个接口的配置
     * itxinfei（心飞为你飞）
     * @param setting
     * @return 监控配置
     **/
    LogMonitorSetting getOneSetting(LogMonitorSetting setting);

    /**
     * 获取一个接口的配置（DEC-17：出参用 VO，不裸返实体）
     *
     * @param setting 查询条件
     * @return 监控配置 VO
     */
    MonitorSettingVO getOneSettingVO(LogMonitorSetting setting);

    /**
     * 查询一个监控地址的所有参数
     * itxinfei（心飞为你飞）
     * @param server
     * @param url
     * @return 该地址下的监控参数列表
     **/
    List<LogMonitorParam> queryParamByPath(String server, String url);
}
