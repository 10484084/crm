package com.anfu.crm.security;

import com.anfu.crm.common.error.BizException;
import com.anfu.crm.common.error.ErrorCode;
import com.anfu.crm.config.CrmProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class RateLimitService {
    private final boolean redisEnabled;
    private final StringRedisTemplate redisTemplate;
    private final Map<String, WindowEntry> windows = new ConcurrentHashMap<>();

    public RateLimitService(CrmProperties properties, ObjectProvider<StringRedisTemplate> redisProvider) {
        this.redisEnabled = "redis".equalsIgnoreCase(properties.getAuth().getTokenStore());
        this.redisTemplate = redisEnabled ? redisProvider.getIfAvailable() : null;
    }

    public void consume(String key, int limit, Duration window, String message) {
        long count = increment(key, window);
        if (count > limit) {
            throw new BizException(ErrorCode.TOO_MANY_REQUESTS, message);
        }
    }

    public void reset(String key) {
        if (redisEnabled) {
            redisTemplate.delete(key);
        } else {
            windows.remove(key);
        }
    }

    private long increment(String key, Duration window) {
        if (redisEnabled) {
            Long count = redisTemplate.opsForValue().increment(key);
            if (count != null && count == 1L) {
                redisTemplate.expire(key, window);
            }
            return count == null ? 1L : count;
        }
        long now = System.currentTimeMillis();
        WindowEntry entry = windows.compute(key, (ignored, current) -> {
            if (current == null || current.expireAt() <= now) {
                return new WindowEntry(1, now + window.toMillis());
            }
            return new WindowEntry(current.count() + 1, current.expireAt());
        });
        return entry.count();
    }

    private record WindowEntry(long count, long expireAt) {
    }
}
