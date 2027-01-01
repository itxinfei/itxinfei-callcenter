package com.itxinfei.callcenter.log.service;

import com.alibaba.fastjson2.JSONArray;
import com.itxinfei.callcenter.log.properties.MonitorRestfulProperties;

import java.util.List;
import java.util.Map;

/**
 * @author itxinfei（心飞为你飞）
 * @date 2021-04-02 11:25
 */
public interface TaskService {

    /**
     * 接口监控实现
     * itxinfei（心飞为你飞）
     * @param route
     * @return void
     **/
    void process(MonitorRestfulProperties.Route route);

    /**
     * 获取服务分组列表
     * itxinfei（心飞为你飞）
     * @param name
     * @return java.util.List<java.util.Map<java.lang.String,java.lang.Object>>
     **/
    JSONArray tagList(MonitorRestfulProperties.Route name);

    /**
     * 获取一个监控得树形列表
     * @author itxinfei（心飞为你飞）
     * @return com.alibaba.fastjson2.JSONArray
     * @param route
     */
    JSONArray tree(MonitorRestfulProperties.Route route);

    /**
     * 获取一个接口下的所有参数
     * @author itxinfei（心飞为你飞）
     * @param route
     * @param path
     * @return java.util.List<java.util.Map<java.lang.String,java.lang.Object>>
     */
    List<Map<String, Object>> getParams(MonitorRestfulProperties.Route route, String tag, String path);
}
