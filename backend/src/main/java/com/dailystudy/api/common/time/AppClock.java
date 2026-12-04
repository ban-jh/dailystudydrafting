package com.dailystudy.api.common.time;

import com.dailystudy.api.common.settings.ServiceSettings;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.springframework.stereotype.Component;

/** 서비스 기준 시각(서비스 설정 TIMEZONE, 기본 Asia/Seoul). "오늘"과 공개 시간 판단은 모두 이 시각으로 한다. */
@Component
public class AppClock {

    private final ServiceSettings settings;

    public AppClock(ServiceSettings settings) {
        this.settings = settings;
    }

    public ZoneId zone() {
        return ZoneId.of(settings.get(ServiceSettings.TIMEZONE, "Asia/Seoul"));
    }

    public LocalDate today() {
        return LocalDate.now(zone());
    }

    public LocalDateTime now() {
        return LocalDateTime.now(zone());
    }
}
