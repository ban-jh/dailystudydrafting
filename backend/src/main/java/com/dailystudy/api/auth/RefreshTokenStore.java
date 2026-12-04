package com.dailystudy.api.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * 리프레시 토큰(14일). 무작위 값을 쿠키로 주고 Redis 에는 해시만 저장한다.
 * 재발급할 때마다 새 토큰으로 바꾸고(회전), 사용자별 목록으로 한꺼번에 폐기할 수 있다.
 */
@Component
public class RefreshTokenStore {

    private static final String TOKEN_KEY = "auth:rt:";
    private static final String USER_KEY = "auth:rt:user:";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final StringRedisTemplate redis;
    private final Duration ttl;

    public RefreshTokenStore(StringRedisTemplate redis, @Value("${app.jwt.refresh-token-days}") long days) {
        this.redis = redis;
        this.ttl = Duration.ofDays(days);
    }

    public Duration ttl() {
        return ttl;
    }

    public String issue(long userId) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        String hash = hash(token);
        redis.opsForValue().set(TOKEN_KEY + hash, Long.toString(userId), ttl);
        redis.opsForSet().add(USER_KEY + userId, hash);
        redis.expire(USER_KEY + userId, ttl);
        return token;
    }

    /** 토큰의 사용자 ID. 없거나 만료면 비어 있다. */
    public Optional<Long> find(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        String userId = redis.opsForValue().get(TOKEN_KEY + hash(token));
        return Optional.ofNullable(userId).map(Long::parseLong);
    }

    public void revoke(String token) {
        if (token == null || token.isBlank()) {
            return;
        }
        String hash = hash(token);
        String userId = redis.opsForValue().getAndDelete(TOKEN_KEY + hash);
        if (userId != null) {
            redis.opsForSet().remove(USER_KEY + userId, hash);
        }
    }

    /** 비밀번호 변경·정지·역할 변경 시 해당 사용자의 모든 로그인을 끊는다. */
    public void revokeAll(long userId) {
        Set<String> hashes = redis.opsForSet().members(USER_KEY + userId);
        if (hashes != null) {
            hashes.forEach(h -> redis.delete(TOKEN_KEY + h));
        }
        redis.delete(USER_KEY + userId);
    }

    static String hash(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
