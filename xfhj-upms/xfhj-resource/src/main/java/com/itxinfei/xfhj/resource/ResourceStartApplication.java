package com.itxinfei.xfhj.resource;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import com.itxinfei.xfhj.common.constants.AppConstant;
import com.itxinfei.xfhj.platform.deploy.XfhjApplication;

/**
 * 资源服务启动类
 * <p>
 * 文件管理微服务的启动入口
 * </p>
 *
 * @author mr.g
 */
@SpringBootApplication
@EnableFeignClients(basePackages = {"com.itxinfei.xfhj.*.api"})
public class ResourceStartApplication {

    public static void main(String[] args) {
        XfhjApplication.run(AppConstant.JPOWER_RESOURCE, ResourceStartApplication.class,args);
    }

}
