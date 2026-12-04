package com.dailystudy.api.auth;

import com.dailystudy.api.common.error.BusinessException;
import com.dailystudy.api.common.error.ErrorCode;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/** 로그인 실패 5회 → 10분 잠금 (이메일 기준, Redis). 성공하면 실패 횟수를 지운다. */
@Component
public class LoginAttemptGuard {

    private static final String KEY = "auth:fail:";

    private final StringRedisTemplate redis;
    private final int maxFailures;
    private final Duration lockTime;

    public LoginAttemptGuard(StringRedisTemplate redis, @Value("${app.auth.login-max-failures}") int maxFailures,
            @Value("${app.auth.login-lock-minutes}") long lockMinutes) {
        this.redis = redis;
        this.maxFailures = maxFailures;
        this.lockTime = Duration.ofMinutes(lockMinutes);
    }

    public void checkNotLocked(String email) {
        String value = redis.opsForValue().get(KEY + email);
        if (value != null && Integer.parseInt(value) >= maxFailures) {
            throw new BusinessException(ErrorCode.LOGIN_LOCKED);
        }
    }

    /** 실패를 기록한다. 이번 실패로 잠기면 true. */
    public boolean recordFailure(String email) {
        Long count = redis.opsForValue().increment(KEY + email);
        if (count != null && count == 1) {
            redis.expire(KEY + email, lockTime);
        }
        if (count != null && count >= maxFailures) {
            redis.expire(KEY + email, lockTime);
            return true;
        }
        return false;
    }

    public void reset(String email) {
        redis.delete(KEY + email);
    }
}
