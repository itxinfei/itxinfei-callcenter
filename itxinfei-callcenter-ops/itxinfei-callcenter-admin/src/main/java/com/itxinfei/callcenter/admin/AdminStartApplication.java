package com.itxinfei.callcenter.admin;

import de.codecentric.boot.admin.server.config.EnableAdminServer;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import com.itxinfei.callcenter.common.constants.AppConstant;
import com.itxinfei.callcenter.platform.config.CallcenterJacksonConfig;
import com.itxinfei.callcenter.platform.deploy.CallcenterApplication;
import com.itxinfei.callcenter.platform.log.config.SkywalkingConfig;

/**
 * spring boot admin启动入口
 *
 * @author itxinfei（心飞为你飞）
 */
@SpringBootApplication(
        exclude = {
			SkywalkingConfig.class,
			CallcenterJacksonConfig.class,
        }
)
@EnableAdminServer
public class AdminStartApplication {

    public static void main(String[] args) {
        CallcenterApplication.run(AppConstant.ITXINFEI_CALLCENTER_ADMIN, AdminStartApplication.class, args);
    }

}
