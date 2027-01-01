package com.itxinfei.callcenter.maxkb.config;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.github.lianjiatech.retrofit.spring.boot.config.RetrofitAutoConfiguration;
import com.github.lianjiatech.retrofit.spring.boot.core.DefaultBaseUrlParser;
import com.github.lianjiatech.retrofit.spring.boot.core.ErrorDecoder;
import com.github.lianjiatech.retrofit.spring.boot.core.RetrofitScan;
import com.itxinfei.callcenter.maxkb.config.property.MaxKBProperty;
import com.itxinfei.callcenter.maxkb.config.retrofit.BodyCodeConverterFactory;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.maxkb.config.retrofit.HttpErrorDecoder;
import com.itxinfei.callcenter.maxkb.config.retrofit.PathBaseUrlParser;
import org.springframework.boot.autoconfigure.AutoConfigureBefore;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import retrofit2.converter.jackson.JacksonConverterFactory;

/**
 * @author itxinfei（心飞为你飞）
 */
@Configuration
@AutoConfigureBefore(RetrofitAutoConfiguration.class)
@EnableConfigurationProperties(MaxKBProperty.class)
@RetrofitScan("com.itxinfei.callcenter.maxkb.client")
public class RetrofitConfiguration {

    @Bean
    public DefaultBaseUrlParser defaultBaseUrlParser(){
        return new PathBaseUrlParser();
    }

    /**
     * retrofit2 的 converter-jackson 只支持 Jackson 2，无法复用容器里的 Jackson 3 mapper。
     * 这里按原全局 mapper 的行为独立构建：下划线命名、忽略 null、长整型达到 16 位转字符串。
     */
    @Bean
    public JacksonConverterFactory retrofitJacksonConverterFactory() {
        ObjectMapper ob = new ObjectMapper();
        ob.setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);
        ob.setSerializationInclusion(JsonInclude.Include.NON_NULL);
        // MaxKB 各接口响应可能带额外字段（如 status/traceId），平台 R 只认自身字段，忽略未知属性
        ob.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        JsonSerializer<Long> longToString = new JsonSerializer<>() {
            @Override
            public void serialize(Long value, JsonGenerator gen, SerializerProvider serializers) throws java.io.IOException {
                String text = Fc.toStr(value);
                if (text.length() >= 16) {
                    gen.writeString(text);
                } else {
                    gen.writeNumber(value.longValue());
                }
            }
        };
        SimpleModule longModule = new SimpleModule("callcenterRetrofitLongToString");
        longModule.addSerializer(Long.class, longToString);
        longModule.addSerializer(Long.TYPE, longToString);
        ob.registerModule(longModule);
        return JacksonConverterFactory.create(ob);
    }

    @Bean
    public ErrorDecoder.DefaultErrorDecoder retrofitDefaultErrorDecoder() {
        return new HttpErrorDecoder();
    }

    @Bean
    public BodyCodeConverterFactory bodyCodeConverterFactory(){
        return new BodyCodeConverterFactory();
    }

}
