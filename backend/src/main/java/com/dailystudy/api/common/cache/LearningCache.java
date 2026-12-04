package com.dailystudy.api.common.cache;

import java.time.Duration;
import java.util.Optional;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * 오늘의 학습 Redis 캐시(12_개발기준 8장: 게시·수정 시 무효화).
 * 키에 버전 번호를 넣어 무효화한다: 관리자 쪽 변경(스케줄 저장·게시·취소, 콘텐츠 승인·중지·재개)은 전체 버전,
 * 학생 쪽 변경(수강 과목, 학년, 개인 학습일 조정, 일정, 제출)은 학생 버전을 올린다. 옛 키는 TTL 로 사라진다.
 */
@Component
public class LearningCache {

    private static final String GLOBAL = "cache:today:ver";
    private static final String STUDENT = "cache:today:ver:s:";
    private static final Duration TTL = Duration.ofMinutes(10);

    private final StringRedisTemplate redis;

    public LearningCache(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public void bumpGlobal() {
        redis.opsForValue().increment(GLOBAL);
    }

    public void bumpStudent(long studentId) {
        redis.opsForValue().increment(STUDENT + studentId);
        redis.expire(STUDENT + studentId, Duration.ofDays(2));
    }

    public String todayKey(long studentId, String date) {
        String g = Optional.ofNullable(redis.opsForValue().get(GLOBAL)).orElse("0");
        String s = Optional.ofNullable(redis.opsForValue().get(STUDENT + studentId)).orElse("0");
        return "cache:today:" + date + ":" + g + ":" + studentId + ":" + s;
    }

    public Optional<String> get(String key) {
        return Optional.ofNullable(redis.opsForValue().get(key));
    }

    public void put(String key, String value) {
        redis.opsForValue().set(key, value, TTL);
    }
}
