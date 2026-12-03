package com.itxinfei.xfhj.platform.auth.config.data;

import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.client.RestTemplate;
import com.itxinfei.xfhj.platform.constants.ClientNameConstant;
import com.itxinfei.xfhj.platform.deploy.property.XfhjProperties;
import com.itxinfei.xfhj.platform.rsp.R;
import com.itxinfei.xfhj.platform.util.Fc;
import com.itxinfei.xfhj.platform.util.GuavaCache;
import com.itxinfei.xfhj.platform.util.MapUtil;
import com.itxinfei.xfhj.platform.util.SpringUtil;

import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * @author mr.g
 * @date 2022-09-07 19:45
 */
public class SystemClient {

    private static final GuavaCache<Map<String,Object>> CLIENT_CACHE = GuavaCache.getInstance(1L, TimeUnit.MINUTES);

    public static String client(String code){

        Map<String,Object> map = CLIENT_CACHE.get(code);
        if (Fc.isNull(map)){
            XfhjProperties.Server server = SpringUtil.getBean(XfhjProperties.class).getServer();
            if (server == XfhjProperties.Server.BOOT){
                try {
                    map = SpringUtil.getBean(JdbcTemplate.class).queryForMap("select name,client_code as clientCode,client_secret as clientSecret,access_token_validity as accessTokenValidity,refresh_token_validity as refreshTokenValidity from tb_core_client where client_code = ?",code);
                } catch (EmptyResultDataAccessException e){
                    map = null;
                }
            }else {
                R<Map<String,Object>> r = SpringUtil.getBean(RestTemplate.class).getForObject("http://"+ ClientNameConstant.getInstance().getJpowerSystem()+"/core/client/getClientByClientCode?clientCode="+code, R.class);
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
