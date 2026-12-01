package com.qidiangk.xfhj.platform.exception.utils;

import com.alibaba.fastjson2.JSONObject;
import com.qidiangk.xfhj.platform.deploy.property.XfhjProperties;
import com.qidiangk.xfhj.platform.exception.model.LogDTO;
import com.qidiangk.xfhj.platform.util.user.model.UserDto;
import com.qidiangk.xfhj.platform.util.Fc;
import com.qidiangk.xfhj.platform.util.WebUtil;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;

/**
 * 补全日志信息
 *
 * @Author mr.g
 * @Date 2021/5/1 0001 17:15
 */
public class FieldCompletionUtil {

    public static void requestInfo(LogDTO operLog, HttpServletRequest request){
        if (Fc.isNull(request)){
            return;
        }

        Map<String, String[]> map = request.getParameterMap();
        String params = JSONObject.toJSONString(map);
        operLog.setUrl(request.getRequestURI());
        operLog.setParam(params);
        operLog.setMethod(request.getMethod());
        operLog.setOperIp(WebUtil.getIp());
    }

    public static void userInfo(LogDTO operLog, UserDto currentUser){
        if (Fc.isNull(currentUser)){
            return;
        }

        operLog.setClientCode(currentUser.getClientCode());
        operLog.setOperName(currentUser.getUserName());
        operLog.setOperUserType(currentUser.getIsSysUser());
    }

    public static void serverInfo(LogDTO operateLog, XfhjProperties properties) {
        operateLog.setEnv(properties.getEnv());
        operateLog.setServerName(properties.getApplicationName());
        operateLog.setServerHost(properties.getHostName());
        operateLog.setServerIp(properties.getIp());
    }
}

