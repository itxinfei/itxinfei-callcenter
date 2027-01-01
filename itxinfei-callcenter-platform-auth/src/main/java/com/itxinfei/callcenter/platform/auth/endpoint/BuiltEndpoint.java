package com.itxinfei.callcenter.platform.auth.endpoint;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.itxinfei.callcenter.platform.auth.config.FunctionGenerate;

import java.util.List;
import java.util.Map;

/**
 * @author itxinfei（心飞为你飞）
 * @date 2022/10/5 17:08
 */
@RestController
@RequestMapping
public class BuiltEndpoint {

    public static final String PATH = "/getAllFunction";


    @GetMapping(value = PATH)
    public Map<String,List<Map<String,Object>>> getAllFunction(){
        return FunctionGenerate.functions;
    }

}
