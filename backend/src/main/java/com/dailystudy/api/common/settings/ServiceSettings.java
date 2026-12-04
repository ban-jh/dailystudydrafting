package com.dailystudy.api.common.settings;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 서비스 설정(SERVICE_SETTING) 조회. 요청마다 DB 를 읽지 않도록 메모리에 두고,
 * 변경 시 즉시, 그 밖에는 30초마다 다시 읽는다(서버가 여러 대여도 30초 안에 맞춰진다).
 */
@Component
public class ServiceSettings {

    public static final String MAINTENANCE_MODE = "MAINTENANCE_MODE";
    public static final String SIGNUP_ENABLED = "SIGNUP_ENABLED";
    public static final String TIMEZONE = "TIMEZONE";
    public static final String MIN_MATERIALS = "MIN_MATERIALS";
    public static final String MIN_CHECK_QUESTIONS = "MIN_CHECK_QUESTIONS";
    public static final String MIN_BASIC_QUESTIONS = "MIN_BASIC_QUESTIONS";
    public static final String MIN_ADVANCED_QUESTIONS = "MIN_ADVANCED_QUESTIONS";

    public record SettingRow(String settingKey, String settingValue, String description) {
    }

    @Mapper
    public interface SettingMapper {
        @Select("SELECT SETTING_KEY, SETTING_VALUE, DESCRIPTION FROM SERVICE_SETTING ORDER BY SETTING_KEY")
        List<SettingRow> findAll();

        @Update("UPDATE SERVICE_SETTING SET SETTING_VALUE = #{value}, UPDATED_BY = #{actorId} WHERE SETTING_KEY = #{key}")
        int update(@Param("key") String key, @Param("value") String value, @Param("actorId") long actorId);

        @Insert("""
                INSERT INTO SETTING_HISTORY (SETTING_KEY, BEFORE_VALUE, AFTER_VALUE, CHANGED_BY, CHANGED_AT, CREATED_BY)
                VALUES (#{key}, #{before}, #{after}, #{actorId}, NOW(), #{actorId})
                """)
        void insertHistory(@Param("key") String key, @Param("before") String before, @Param("after") String after,
                @Param("actorId") long actorId);
    }

    private final SettingMapper mapper;
    private volatile Map<String, SettingRow> cache = Map.of();

    public ServiceSettings(SettingMapper mapper) {
        this.mapper = mapper;
    }

    @Scheduled(initialDelay = 0, fixedDelay = 30_000)
    public void reload() {
        Map<String, SettingRow> next = new ConcurrentHashMap<>();
        for (SettingRow row : mapper.findAll()) {
            next.put(row.settingKey(), row);
        }
        cache = next;
    }

    private SettingRow row(String key) {
        if (cache.isEmpty()) {
            reload();
        }
        return cache.get(key);
    }

    public String get(String key, String fallback) {
        SettingRow r = row(key);
        return r == null ? fallback : r.settingValue();
    }

    public boolean bool(String key) {
        return Boolean.parseBoolean(get(key, "false"));
    }

    public int integer(String key, int fallback) {
        try {
            return Integer.parseInt(get(key, Integer.toString(fallback)).trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public List<SettingRow> all() {
        if (cache.isEmpty()) {
            reload();
        }
        return cache.values().stream().sorted((a, b) -> a.settingKey().compareTo(b.settingKey())).toList();
    }

    public boolean exists(String key) {
        return row(key) != null;
    }

    /** 값을 바꾸고 변경 이력을 남긴다. 값이 같으면 아무것도 하지 않고 false. */
    @Transactional
    public boolean update(String key, String value, long actorId) {
        reload();
        SettingRow before = cache.get(key);
        if (before == null || before.settingValue().equals(value)) {
            return false;
        }
        mapper.update(key, value, actorId);
        mapper.insertHistory(key, before.settingValue(), value, actorId);
        reload();
        return true;
    }
}
