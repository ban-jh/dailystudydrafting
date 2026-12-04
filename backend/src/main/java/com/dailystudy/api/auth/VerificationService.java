package com.dailystudy.api.auth;

import com.dailystudy.api.common.error.BusinessException;
import com.dailystudy.api.common.error.ErrorCode;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * 이메일 인증번호(6자리, 5분 유효, 5회 오입력 시 폐기)와 확인 후 일회용 토큰(10분).
 * 인증번호는 Redis 에 해시로만 저장하고, 같은 이메일 재발송은 60초 간격으로 제한한다.
 */
@Component
public class VerificationService {

    public static final String PURPOSE_RESET_PASSWORD = "RESET_PASSWORD";

    private static final Duration CODE_TTL = Duration.ofMinutes(5);
    private static final Duration TOKEN_TTL = Duration.ofMinutes(10);
    private static final Duration RESEND_INTERVAL = Duration.ofSeconds(60);
    private static final int MAX_ATTEMPTS = 5;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final StringRedisTemplate redis;

    public VerificationService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    private static String codeKey(String purpose, String email) {
        return "auth:vc:" + purpose + ":" + email;
    }

    /** 새 인증번호를 만든다. 재발송 간격 안이면 INVALID_STATE. */
    public String issueCode(String purpose, String email) {
        Boolean first = redis.opsForValue().setIfAbsent("auth:vc:cool:" + email, "1", RESEND_INTERVAL);
        if (!Boolean.TRUE.equals(first)) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "인증번호는 1분 뒤에 다시 받을 수 있습니다.");
        }
        String code = "%06d".formatted(RANDOM.nextInt(1_000_000));
        String key = codeKey(purpose, email);
        redis.delete(key);
        redis.opsForHash().putAll(key, Map.of("hash", RefreshTokenStore.hash(code), "attempts", "0"));
        redis.expire(key, CODE_TTL);
        return code;
    }

    /** 인증번호가 맞으면 일회용 확인 토큰을 준다. */
    public String confirm(String purpose, String email, String code) {
        String key = codeKey(purpose, email);
        Object hash = redis.opsForHash().get(key, "hash");
        if (hash == null) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "인증번호가 만료되었습니다. 다시 받아 주세요.");
        }
        if (!hash.equals(RefreshTokenStore.hash(code))) {
            Long attempts = redis.opsForHash().increment(key, "attempts", 1);
            if (attempts >= MAX_ATTEMPTS) {
                redis.delete(key);
                throw new BusinessException(ErrorCode.INVALID_STATE, "인증번호를 5회 잘못 입력했습니다. 다시 받아 주세요.");
            }
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "인증번호가 일치하지 않습니다.");
        }
        redis.delete(key);
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        redis.opsForValue().set("auth:vt:" + purpose + ":" + RefreshTokenStore.hash(token), email, TOKEN_TTL);
        return token;
    }

    /** 확인 토큰을 한 번 쓰고 없앤다. 이메일을 돌려준다. */
    public Optional<String> consumeToken(String purpose, String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(redis.opsForValue().getAndDelete("auth:vt:" + purpose + ":" + RefreshTokenStore.hash(token)));
    }
}
