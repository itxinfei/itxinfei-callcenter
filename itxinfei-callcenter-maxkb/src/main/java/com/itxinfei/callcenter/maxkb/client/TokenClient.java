package com.itxinfei.callcenter.maxkb.client;

import com.github.lianjiatech.retrofit.spring.boot.core.RetrofitClient;
import com.itxinfei.callcenter.maxkb.client.po.TokenBO;
import com.itxinfei.callcenter.maxkb.client.po.TokenPO;
import retrofit2.Response;
import retrofit2.http.Body;
import retrofit2.http.POST;
import com.itxinfei.callcenter.platform.rsp.R;

/**
 * MaxKB登录
 *
 * @author itxinfei（心飞为你飞）
 */
@RetrofitClient(baseUrl = "${maxkb.baseUrl}", path = "admin/api")
public interface TokenClient {

    /**
     * 获取Token
     */
    @POST("user/login")
    Response<R<TokenPO>> refresh(@Body TokenBO req);

}
