package com.anfu.crm.security;

import com.anfu.crm.config.CrmProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 刷新令牌存储。默认内存实现便于本地开发；生产通过 crm.auth.token-store=redis 使用 Redis。
 */
@Slf4j
@Component
public class TokenStore {

    private static final String KEY_PREFIX = "crm:refresh:";

    private final boolean redisEnabled;
    private final StringRedisTemplate redisTemplate;
    private final Map<String, Entry> memory = new ConcurrentHashMap<>();

    public TokenStore(CrmProperties properties, ObjectProvider<StringRedisTemplate> redisProvider) {
        this.redisEnabled = "redis".equalsIgnoreCase(properties.getAuth().getTokenStore());
        this.redisTemplate = redisEnabled ? redisProvider.getIfAvailable() : null;
        if (redisEnabled && redisTemplate == null) {
            throw new IllegalStateException("crm.auth.token-store=redis 但 RedisTemplate 不可用");
        }
    }

    public void save(String token, Long userId, Duration ttl) {
        if (redisEnabled) {
            redisTemplate.opsForValue().set(KEY_PREFIX + token, String.valueOf(userId), ttl);
            return;
        }
        memory.put(token, new Entry(userId, System.currentTimeMillis() + ttl.toMillis()));
    }

    public Long find(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        if (redisEnabled) {
            String value = redisTemplate.opsForValue().get(KEY_PREFIX + token);
            return value == null ? null : Long.valueOf(value);
        }
        Entry entry = memory.get(token);
        if (entry == null) {
            return null;
        }
        if (entry.expireAt() < System.currentTimeMillis()) {
            memory.remove(token);
            return null;
        }
        return entry.userId();
    }

    public void remove(String token) {
        if (token == null || token.isBlank()) {
            return;
        }
        if (redisEnabled) {
            redisTemplate.delete(KEY_PREFIX + token);
            return;
        }
        memory.remove(token);
    }

    private record Entry(Long userId, long expireAt) {
    }
}
