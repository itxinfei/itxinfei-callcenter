package com.qidiangk.xfhj.admin;

import de.codecentric.boot.admin.server.config.EnableAdminServer;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import com.qidiangk.xfhj.common.constants.AppConstant;
import com.qidiangk.xfhj.platform.config.XfhjJacksonConfig;
import com.qidiangk.xfhj.platform.deploy.XfhjApplication;
import com.qidiangk.xfhj.platform.log.config.SkywalkingConfig;

/**
 * spring boot admin启动入口
 *
 * @author mr.g
 */
@SpringBootApplication(
        exclude = {
			SkywalkingConfig.class,
			XfhjJacksonConfig.class,
        }
)
@EnableAdminServer
public class AdminStartApplication {

    public static void main(String[] args) {
        XfhjApplication.run(AppConstant.JPOWER_ADMIN, AdminStartApplication.class, args);
    }

}
