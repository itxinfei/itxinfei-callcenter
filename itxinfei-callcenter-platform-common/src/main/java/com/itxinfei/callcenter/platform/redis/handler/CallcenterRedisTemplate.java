package com.itxinfei.callcenter.platform.redis.handler;

import lombok.Getter;
import org.redisson.config.NameMapper;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import com.itxinfei.callcenter.platform.redis.connection.CallcenterRedisConnection;
import com.itxinfei.callcenter.platform.redis.properties.RedisProperties;
import com.itxinfei.callcenter.platform.redis.serializer.CallcenterStringSerializer;

/**
 * @author itxinfei（心飞为你飞）
 * @date 2024-10-27 23:04
 * @description
 */
@Getter
public class CallcenterRedisTemplate extends RedisTemplate<String, Object> {

    private final RedisProperties redisProperties;
    private final RedisPrefixHandler redisPrefixHandler;
    private final NameMapper nameMapper;

    /**
     * Constructs a new <code>StringRedisTemplate</code> instance. {@link #setConnectionFactory(RedisConnectionFactory)}
     * and {@link #afterPropertiesSet()} still need to be called.
     */
    public CallcenterRedisTemplate(RedisProperties redisProperties, RedisPrefixHandler redisPrefixHandler) {
        setKeySerializer(new CallcenterStringSerializer());
        setHashKeySerializer(new CallcenterStringSerializer());
        this.redisProperties = redisProperties;
        this.redisPrefixHandler = redisPrefixHandler;
        nameMapper = new PrefixRedissonHandler(redisProperties.getPrefix(), redisPrefixHandler);
    }

    /**
     * Constructs a new <code>StringRedisTemplate</code> instance. {@link #setConnectionFactory(RedisConnectionFactory)}
     * and {@link #afterPropertiesSet()} still need to be called.
     */
    public CallcenterRedisTemplate(RedisProperties redisProperties, RedisPrefixHandler redisPrefixHandler, NameMapper nameMapper) {
        setKeySerializer(new CallcenterStringSerializer());
        setHashKeySerializer(new CallcenterStringSerializer());
        this.redisProperties = redisProperties;
        this.redisPrefixHandler = redisPrefixHandler;
        this.nameMapper = nameMapper;
    }

    /**
     * Constructs a new <code>StringRedisTemplate</code> instance ready to be used.
     *
     * @param connectionFactory connection factory for creating new connections
     */
    public CallcenterRedisTemplate(RedisConnectionFactory connectionFactory, RedisProperties redisProperties, RedisPrefixHandler redisPrefixHandler) {
        this(redisProperties, redisPrefixHandler);
        setConnectionFactory(connectionFactory);
        afterPropertiesSet();
    }

    /**
     * Constructs a new <code>StringRedisTemplate</code> instance ready to be used.
     *
     * @param connectionFactory connection factory for creating new connections
     */
    public CallcenterRedisTemplate(RedisConnectionFactory connectionFactory, RedisProperties redisProperties, RedisPrefixHandler redisPrefixHandler, NameMapper nameMapper) {
        this(redisProperties, redisPrefixHandler, nameMapper);
        setConnectionFactory(connectionFactory);
        afterPropertiesSet();
    }

    @Override
    protected RedisConnection preProcessConnection(RedisConnection connection, boolean existingConnection) {
        return new CallcenterRedisConnection(connection, redisProperties.getPrefix(), redisPrefixHandler, nameMapper, getKeySerializer());
    }

}
