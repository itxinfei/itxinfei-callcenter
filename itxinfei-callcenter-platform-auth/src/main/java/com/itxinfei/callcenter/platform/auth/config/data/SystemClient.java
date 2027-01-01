package com.itxinfei.callcenter.platform.auth.config.data;

import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.client.RestTemplate;
import com.itxinfei.callcenter.platform.constants.ClientNameConstant;
import com.itxinfei.callcenter.platform.deploy.property.CallcenterProperties;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.util.GuavaCache;
import com.itxinfei.callcenter.platform.util.MapUtil;
import com.itxinfei.callcenter.platform.util.SpringUtil;

import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * @author itxinfei（心飞为你飞）
 * @date 2022-09-07 19:45
 */
public class SystemClient {

    private static final GuavaCache<Map<String,Object>> CLIENT_CACHE = GuavaCache.getInstance(1L, TimeUnit.MINUTES);

    public static String client(String code){

        Map<String,Object> map = CLIENT_CACHE.get(code);
        if (Fc.isNull(map)){
            CallcenterProperties.Server server = SpringUtil.getBean(CallcenterProperties.class).getServer();
            if (server == CallcenterProperties.Server.BOOT){
                try {
                    map = SpringUtil.getBean(JdbcTemplate.class).queryForMap("select name,client_code as clientCode,client_secret as clientSecret,access_token_validity as accessTokenValidity,refresh_token_validity as refreshTokenValidity from tb_core_client where client_code = ?",code);
                } catch (EmptyResultDataAccessException e){
                    map = null;
                }
            }else {
                R<Map<String,Object>> r = SpringUtil.getBean(RestTemplate.class).getForObject("http://"+ ClientNameConstant.getInstance().getCallcenterSystem()+"/core/client/getClientByClientCode?clientCode="+code, R.class);
                map = r.getData();
            }
            CLIENT_CACHE.put(code,map);
        }
        if (Fc.isEmpty(map)){
            return null;
        }
        return MapUtil.getStr(map,"clientSecret");
    }

}
