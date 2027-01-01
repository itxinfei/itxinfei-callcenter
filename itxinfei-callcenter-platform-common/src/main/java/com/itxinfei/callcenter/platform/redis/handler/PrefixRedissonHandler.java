package com.itxinfei.callcenter.platform.redis.handler;

import lombok.AllArgsConstructor;
import org.redisson.config.NameMapper;
import org.springframework.util.AntPathMatcher;
import com.itxinfei.callcenter.platform.redis.properties.RedisProperties;
import com.itxinfei.callcenter.platform.redis.utils.CachePrefix;
import com.itxinfei.callcenter.platform.constants.StringPool;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.util.StringUtil;

/**
 * 前缀生成器
 *
 * @author itxinfei（心飞为你飞）
 * @date 2024-10-24 23:35
 */
@AllArgsConstructor
public class PrefixRedissonHandler implements NameMapper {

    private final RedisProperties.Prefix prefixProperties;
    private final RedisPrefixHandler redisPrefixHandler;
    private static final AntPathMatcher ANT_PATH_MATCHER = new AntPathMatcher();

    /**
     * 是否忽略前缀
     *
     * @author itxinfei（心飞为你飞）
     * @param key Redis键
     * @return
     **/
    private boolean ignore(String key){
        return Fc.isNull(redisPrefixHandler) ||
                Fc.isBlank(key) ||
                CachePrefix.isClear() ||
                !prefixProperties.getEnabled();
    }

    @Override
    public String map(String name) {

        // 如果清除了缓存前缀 就不处理
        if (ignore(name) || prefixProperties.getIgnore().stream().anyMatch(pattern -> ANT_PATH_MATCHER.match(pattern, name))){
            return name;
        }

        return StringUtil.concat(redisPrefixHandler.getPrefix(name), StringPool.COLON, name);
    }

    @Override
    public String unmap(String name) {

        // 如果清除了缓存前缀 就不处理
        if (ignore(name) || !StringUtil.contains(name, StringPool.COLON)){
            return name;
        }

        String keyAfter = StringUtil.subAfter(name, StringPool.COLON, false);
        if (prefixProperties.getIgnore().stream().anyMatch(pattern -> ANT_PATH_MATCHER.match(pattern, keyAfter))){
            return name;
        }
        String keyBefore = StringUtil.subBefore(name, StringPool.COLON, false);
        String prefix = redisPrefixHandler.getPrefix(keyAfter);

        if (Fc.equalsValue(keyBefore, prefix)){
            return keyAfter;
        } else {
            if (prefixProperties.getIgnore().stream().anyMatch(pattern -> ANT_PATH_MATCHER.match(pattern, name))){
                return name;
            }
        }

        return null;
    }
}
