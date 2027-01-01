package com.itxinfei.callcenter.platform.exception.client;

import com.itxinfei.callcenter.platform.exception.model.ErrorLogDTO;
import com.itxinfei.callcenter.platform.exception.model.LoginLogDTO;
import com.itxinfei.callcenter.platform.exception.model.OperateLogDTO;

/**
 * Feign接口类
 *
 * @author itxinfei（心飞为你飞）
 */
public interface LogClient {

	/**
	 * 保存操作日志
	 * @param operateLog
	 * @return
	 */
	void saveOperateLog(OperateLogDTO operateLog);

	/**
	 * 保存错误日志
	 * @author itxinfei（心飞为你飞）
	 * @param errorLog
	 	 * @return 保存结果
	 */
	void saveErrorLog(ErrorLogDTO errorLog);

	/**
	 * 保存登录日志
	 * @param loginLog 登录日志（账号、IP、结果、失败原因）
	 */
	void saveLoginLog(LoginLogDTO loginLog);

}

