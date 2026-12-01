package com.qidiangk.xfhj.log;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import com.qidiangk.xfhj.common.constants.AppConstant;
import com.qidiangk.xfhj.platform.deploy.XfhjApplication;

/**
 * 日志服务启动入口
 *
 * @author mr.g
 */
@SpringBootApplication
@EnableFeignClients(basePackages = {"com.qidiangk.xfhj.*.api"})
public class LogStartApplication {

    public static void main(String[] args) {
        XfhjApplication.run(AppConstant.JPOWER_LOG, LogStartApplication.class,args);
    }

}
