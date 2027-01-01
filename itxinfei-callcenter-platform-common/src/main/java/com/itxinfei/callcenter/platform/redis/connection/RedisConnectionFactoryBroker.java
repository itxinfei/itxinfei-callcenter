package com.itxinfei.callcenter.platform.redis.connection;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.connection.RedisClusterConnection;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.RedisSentinelConnection;
import org.springframework.data.redis.serializer.RedisSerializer;
import com.itxinfei.callcenter.platform.redis.handler.PrefixRedissonHandler;
import com.itxinfei.callcenter.platform.redis.handler.RedisPrefixHandler;
import com.itxinfei.callcenter.platform.redis.properties.RedisProperties;

/**
 * @author itxinfei（心飞为你飞）
 * @date 2024-11-1 22:46
 * @description
 */
@RequiredArgsConstructor
public class RedisConnectionFactoryBroker implements RedisConnectionFactory {

    private final RedisConnectionFactory redisConnectionFactory;
    private final RedisProperties redisProperties;
    private final RedisPrefixHandler redisPrefixHandler;

    @Override
    public RedisConnection getConnection() {
        return new CallcenterRedisConnection(redisConnectionFactory.getConnection(), redisProperties.getPrefix(), redisPrefixHandler, new PrefixRedissonHandler(redisProperties.getPrefix(), redisPrefixHandler), RedisSerializer.string());
    }

    @Override
    public RedisClusterConnection getClusterConnection() {
        return redisConnectionFactory.getClusterConnection();
    }

    @Override
    public boolean getConvertPipelineAndTxResults() {
        return redisConnectionFactory.getConvertPipelineAndTxResults();
    }

    @Override
    public RedisSentinelConnection getSentinelConnection() {
        return redisConnectionFactory.getSentinelConnection();
    }

    @Override
    public DataAccessException translateExceptionIfPossible(RuntimeException ex) {
        return redisConnectionFactory.translateExceptionIfPossible(ex);
    }

}
