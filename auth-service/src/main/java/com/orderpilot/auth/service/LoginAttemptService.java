package com.orderpilot.auth.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
public class LoginAttemptService {

    private static final String KEY_PREFIX = "auth:login:attempts:";

    private final StringRedisTemplate redisTemplate;
    private final int maxAttempts;
    private final Duration lockDuration;

    public LoginAttemptService(StringRedisTemplate redisTemplate,
                               @Value("${app.security.login.max-attempts:5}") int maxAttempts,
                               @Value("${app.security.login.lock-duration:PT15M}") Duration lockDuration) {
        this.redisTemplate = redisTemplate;
        this.maxAttempts = maxAttempts;
        this.lockDuration = lockDuration;
    }

    public boolean isLocked(String email) {
        String value = redisTemplate.opsForValue().get(key(email));
        if (value == null) {
            return false;
        }
        try {
            return Integer.parseInt(value) >= maxAttempts;
        } catch (NumberFormatException ex) {
            return false;
        }
    }

    public void recordFailure(String email) {
        String key = key(email);
        Long attempts = redisTemplate.opsForValue().increment(key);
        if (attempts != null && attempts == 1L) {
            redisTemplate.expire(key, lockDuration);
        }
    }

    public void clearFailures(String email) {
        redisTemplate.delete(key(email));
    }

    private String key(String email) {
        return KEY_PREFIX + email;
    }
}
