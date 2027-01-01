package com.itxinfei.callcenter.platform.redis.config;

import org.redisson.api.RedissonClient;
import org.redisson.spring.cache.CacheConfig;
import org.redisson.spring.starter.RedissonAutoConfiguration;
import org.redisson.spring.starter.RedissonAutoConfigurationV2;
import org.redisson.spring.starter.RedissonAutoConfigurationV4;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigureAfter;
import org.springframework.boot.autoconfigure.AutoConfigureBefore;
import org.springframework.boot.cache.autoconfigure.CacheAutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import com.itxinfei.callcenter.platform.redis.connection.RedisConnectionFactoryBroker;
import com.itxinfei.callcenter.platform.redis.handler.CallcenterRedissonCacheManager;
import com.itxinfei.callcenter.platform.redis.handler.RedisPrefixHandler;
import com.itxinfei.callcenter.platform.redis.properties.RedisProperties;
import com.itxinfei.callcenter.platform.redis.serializer.CodecRedisSerializer;
import com.itxinfei.callcenter.platform.util.MapUtil;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;

/**
 * @author itxinfei（心飞为你飞）
 * @date 2024-10-29 0:30
 * @description
 */
// Redisson starter 实际注册的是 V2/V4（见其 AutoConfiguration.imports），旧名 RedissonAutoConfiguration 只是
// spring.factories 里的兼容入口；只锚旧类会导致排序失效，@ConditionalOnBean(RedissonClient) 评估时
// RedissonClient 尚未注册，本底座的 CacheManager 就不会创建，缓存被 Boot 探测到的 JCache 占位而整体失效。
@AutoConfiguration
@AutoConfigureBefore(CacheAutoConfiguration.class)
@AutoConfigureAfter({RedissonAutoConfiguration.class, RedissonAutoConfigurationV2.class, RedissonAutoConfigurationV4.class})
@EnableConfigurationProperties(RedisProperties.class)
@ConditionalOnMissingBean(CacheManager.class)
public class CacheManagerConfig {

    @Bean
    @ConditionalOnBean(RedissonClient.class)
    public CallcenterRedissonCacheManager redissonCacheManager(RedissonClient redissonClient, RedisProperties redisProperties, @Autowired(required = false) RedisPrefixHandler redisPrefixHandler) {
        CallcenterRedissonCacheManager cacheManager = new CallcenterRedissonCacheManager(redissonClient, redisProperties.getPrefix(), redisPrefixHandler);
        cacheManager.setAllowNullValues(redisProperties.getCacheManager().getAllowNullValues());
        cacheManager.setConfig(redisProperties.getCacheManager().getKeys());
        return cacheManager;
    }

    @Bean
    @ConditionalOnBean(RedisConnectionFactory.class)
    @ConditionalOnMissingBean(RedissonClient.class)
    public RedisCacheManager redisCacheManager(RedisConnectionFactory redisConnectionFactory,
                                               CodecRedisSerializer redisSerializer,
                                               RedisProperties redisProperties,
                                               @Autowired(required = false) RedisPrefixHandler redisPrefixHandler) {

        RedisProperties.CacheManager cacheProperties = redisProperties.getCacheManager();

        Map<String, CacheConfig> configs = cacheProperties.getKeys();
        Map<String, RedisCacheConfiguration> map = MapUtil.newHashMap();
        //自定义的缓存过期时间配置
        Optional.ofNullable(configs).ifPresent(config ->
                config.forEach((key, cache) -> {
                    map.put(key, handleRedisCacheConfiguration(redisSerializer, cache.getTTL(), cacheProperties.getAllowNullValues(), RedisCacheConfiguration.defaultCacheConfig()));
                })
        );

        return RedisCacheManager
                .builder(new RedisConnectionFactoryBroker(redisConnectionFactory, redisProperties, redisPrefixHandler))
                .cacheDefaults(handleRedisCacheConfiguration(redisSerializer, 0, cacheProperties.getAllowNullValues(), RedisCacheConfiguration.defaultCacheConfig()))
                .withInitialCacheConfigurations(map)
                .build();
    }

    private RedisCacheConfiguration handleRedisCacheConfiguration(CodecRedisSerializer redisSerializer,long ttl, Boolean allowNullValues, RedisCacheConfiguration config) {
        if (ttl > 0) {
            config = config.entryTtl(Duration.ofMillis(ttl));
        }
        if (!allowNullValues) {
            config = config.disableCachingNullValues();
        }

        config.serializeKeysWith(RedisSerializationContext.SerializationPair.fromSerializer(redisSerializer.getKeyRedisSerializer()));
        config.serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(redisSerializer.getValueRedisSerializer()));

        return config;
    }

}
