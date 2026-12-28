package com.orderpilot.inventory.lock;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.util.Collections;
import java.util.UUID;

@Service
public class RedisLockService {

    private static final Duration LOCK_TTL = Duration.ofSeconds(5);
    private static final long WAIT_MILLIS = 2000;
    private static final long RETRY_MILLIS = 50;
    private static final DefaultRedisScript<Long> RELEASE_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end",
            Long.class
    );

    private final StringRedisTemplate redisTemplate;

    public RedisLockService(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public String acquire(String key) {
        String token = UUID.randomUUID().toString();
        long deadline = System.currentTimeMillis() + WAIT_MILLIS;

        while (true) {
            Boolean acquired = redisTemplate.opsForValue().setIfAbsent(key, token, LOCK_TTL);
            if (Boolean.TRUE.equals(acquired)) {
                return token;
            }
            if (System.currentTimeMillis() >= deadline) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Stock is busy, please retry");
            }
            try {
                Thread.sleep(RETRY_MILLIS);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Interrupted while waiting for stock lock");
            }
        }
    }

    public void release(String key, String token) {
        redisTemplate.execute(RELEASE_SCRIPT, Collections.singletonList(key), token);
    }
}