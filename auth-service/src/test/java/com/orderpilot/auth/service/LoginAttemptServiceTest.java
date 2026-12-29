package com.orderpilot.auth.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LoginAttemptServiceTest {

    private static final String EMAIL = "ada@example.com";
    private static final String KEY = "auth:login:attempts:ada@example.com";

    private StringRedisTemplate redisTemplate;
    private ValueOperations<String, String> valueOperations;
    private LoginAttemptService service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        redisTemplate = mock(StringRedisTemplate.class);
        valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        service = new LoginAttemptService(redisTemplate, 5, Duration.ofMinutes(15));
    }

    @Test
    void isLockedReturnsFalseWhenThereIsNoAttemptEntry() {
        when(valueOperations.get(KEY)).thenReturn(null);

        assertFalse(service.isLocked(EMAIL));
    }

    @Test
    void isLockedReturnsFalseBelowThresholdAndTrueAtOrAboveIt() {
        when(valueOperations.get(KEY)).thenReturn("4", "5", "9");

        assertFalse(service.isLocked(EMAIL));
        assertTrue(service.isLocked(EMAIL));
        assertTrue(service.isLocked(EMAIL));
    }

    @Test
    void isLockedIgnoresInvalidCounterValues() {
        when(valueOperations.get(KEY)).thenReturn("not-a-number");

        assertFalse(service.isLocked(EMAIL));
    }

    @Test
    void recordFailureSetsExpiryOnlyOnFirstFailure() {
        when(valueOperations.increment(KEY)).thenReturn(1L, 2L);

        service.recordFailure(EMAIL);
        service.recordFailure(EMAIL);

        verify(valueOperations, times(2)).increment(KEY);
        verify(redisTemplate, times(1)).expire(eq(KEY), any(Duration.class));
    }

    @Test
    void recordFailureHandlesNullIncrementWithoutSettingExpiry() {
        when(valueOperations.increment(KEY)).thenReturn(null);

        service.recordFailure(EMAIL);

        verify(redisTemplate, never()).expire(any(String.class), any(Duration.class));
    }

    @Test
    void clearFailuresDeletesTheAttemptCounter() {
        service.clearFailures(EMAIL);

        verify(redisTemplate).delete(KEY);
    }
}
