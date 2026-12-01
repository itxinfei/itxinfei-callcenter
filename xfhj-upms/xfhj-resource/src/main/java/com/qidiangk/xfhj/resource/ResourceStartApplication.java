package com.qidiangk.xfhj.resource;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import com.qidiangk.xfhj.common.constants.AppConstant;
import com.qidiangk.xfhj.platform.deploy.XfhjApplication;

/**
 * 资源服务启动类
 * <p>
 * 文件管理微服务的启动入口
 * </p>
 *
 * @author mr.g
 */
@SpringBootApplication
@EnableFeignClients(basePackages = {"com.qidiangk.xfhj.*.api"})
public class ResourceStartApplication {

    public static void main(String[] args) {
        XfhjApplication.run(AppConstant.JPOWER_RESOURCE, ResourceStartApplication.class,args);
    }

}
