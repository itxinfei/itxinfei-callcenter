package com.itxinfei.callcenter.admin;

import de.codecentric.boot.admin.server.config.EnableAdminServer;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import com.itxinfei.callcenter.common.constants.AppConstant;
import com.itxinfei.callcenter.platform.config.XfhjJacksonConfig;
import com.itxinfei.callcenter.platform.deploy.XfhjApplication;
import com.itxinfei.callcenter.platform.log.config.SkywalkingConfig;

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
        XfhjApplication.run(AppConstant.XFHJ_ADMIN, AdminStartApplication.class, args);
    }

}
