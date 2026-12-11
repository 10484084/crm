package com.anfu.crm.module.auth.service;

import com.anfu.crm.common.error.BizException;
import com.anfu.crm.common.error.ErrorCode;
import com.anfu.crm.config.CrmProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 短信验证码服务。演示环境使用固定验证码；生产切换 Redis 存储。
 */
@Service
public class SmsCodeService {

    private static final String CODE_PREFIX = "crm:sms:code:";
    private static final String COOLDOWN_PREFIX = "crm:sms:cooldown:";

    private final CrmProperties.Sms sms;
    private final boolean redisEnabled;
    private final StringRedisTemplate redisTemplate;
    private final SecureRandom random = new SecureRandom();
    private final Map<String, CodeEntry> codes = new ConcurrentHashMap<>();
    private final Map<String, Long> cooldowns = new ConcurrentHashMap<>();

    public SmsCodeService(CrmProperties properties, ObjectProvider<StringRedisTemplate> redisProvider) {
        this.sms = properties.getSms();
        this.redisEnabled = "redis".equalsIgnoreCase(properties.getAuth().getTokenStore());
        this.redisTemplate = redisEnabled ? redisProvider.getIfAvailable() : null;
    }

    public SmsSendResult send(String phone) {
        if (inCooldown(phone)) {
            throw new BizException(ErrorCode.SMS_TOO_FREQUENT);
        }
        String code = StringUtils.hasText(sms.getFixedCode()) ? sms.getFixedCode() : randomCode();
        saveCode(phone, code);
        markCooldown(phone);
        return new SmsSendResult(mask(phone), StringUtils.hasText(sms.getFixedCode()) ? code : null);
    }

    public void verify(String phone, String code) {
        String expected = readCode(phone);
        if (expected == null || !expected.equals(code)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "短信验证码不正确或已过期");
        }
        clearCode(phone);
    }

    private boolean inCooldown(String phone) {
        if (redisEnabled) {
            return Boolean.TRUE.equals(redisTemplate.hasKey(COOLDOWN_PREFIX + phone));
        }
        Long expireAt = cooldowns.get(phone);
        if (expireAt == null) {
            return false;
        }
        if (expireAt < System.currentTimeMillis()) {
            cooldowns.remove(phone);
            return false;
        }
        return true;
    }

    private void markCooldown(String phone) {
        if (redisEnabled) {
            redisTemplate.opsForValue().set(COOLDOWN_PREFIX + phone, "1", sms.getInterval());
            return;
        }
        cooldowns.put(phone, System.currentTimeMillis() + sms.getInterval().toMillis());
    }

    private void saveCode(String phone, String code) {
        if (redisEnabled) {
            redisTemplate.opsForValue().set(CODE_PREFIX + phone, code, sms.getTtl());
            return;
        }
        codes.put(phone, new CodeEntry(code, System.currentTimeMillis() + sms.getTtl().toMillis()));
    }

    private String readCode(String phone) {
        if (redisEnabled) {
            return redisTemplate.opsForValue().get(CODE_PREFIX + phone);
        }
        CodeEntry entry = codes.get(phone);
        if (entry == null) {
            return null;
        }
        if (entry.expireAt() < System.currentTimeMillis()) {
            codes.remove(phone);
            return null;
        }
        return entry.code();
    }

    private void clearCode(String phone) {
        if (redisEnabled) {
            redisTemplate.delete(CODE_PREFIX + phone);
            return;
        }
        codes.remove(phone);
    }

    private String randomCode() {
        return String.format("%06d", random.nextInt(1_000_000));
    }

    private String mask(String phone) {
        if (phone == null || phone.length() < 7) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    public record SmsSendResult(String phone, String devCode) {
    }

    private record CodeEntry(String code, long expireAt) {
    }
}
