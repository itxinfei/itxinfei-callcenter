package com.itxinfei.callcenter.platform.redis.handler;

import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.redisson.config.NameMapper;
import org.redisson.client.codec.Codec;
import org.redisson.config.*;
import org.redisson.spring.starter.RedissonAutoConfigurationCustomizer;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.util.ReflectUtil;

/**
 * @author itxinfei（心飞为你飞）
 * @date 2024-10-21 0:25
 * @description
 */
@SuppressWarnings("unchecked")
@AllArgsConstructor
@NoArgsConstructor
@Setter
public class CallcenterCustomizerRedissonHandler implements RedissonAutoConfigurationCustomizer {

    private Codec codec;
    private NameMapper nameMapper;

    @Override
    public void customize(Config configuration) {
        if (nameMapper != null){
            SingleServerConfig singleServerConfig = (SingleServerConfig) ReflectUtil.getFieldValue(configuration, "singleServerConfig");
            ClusterServersConfig clusterServersConfig = (ClusterServersConfig) ReflectUtil.getFieldValue(configuration, "clusterServersConfig");
            MasterSlaveServersConfig masterSlaveServersConfig = (MasterSlaveServersConfig) ReflectUtil.getFieldValue(configuration, "masterSlaveServersConfig");
            SentinelServersConfig sentinelServersConfig = (SentinelServersConfig) ReflectUtil.getFieldValue(configuration, "sentinelServersConfig");
            ReplicatedServersConfig replicatedServersConfig = (ReplicatedServersConfig) ReflectUtil.getFieldValue(configuration, "replicatedServersConfig");

            if (Fc.notNull(singleServerConfig)){
                singleServerConfig.setNameMapper(nameMapper);
            }
            if (Fc.notNull(clusterServersConfig)){
                clusterServersConfig.setNameMapper(nameMapper);
            }
            if (Fc.notNull(masterSlaveServersConfig)){
                masterSlaveServersConfig.setNameMapper(nameMapper);
            }
            if (Fc.notNull(sentinelServersConfig)){
                sentinelServersConfig.setNameMapper(nameMapper);
            }
            if (Fc.notNull(replicatedServersConfig)){
                replicatedServersConfig.setNameMapper(nameMapper);
            }
        }
        configuration.setCodec(codec);
    }
}
