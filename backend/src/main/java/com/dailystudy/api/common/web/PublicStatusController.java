package com.dailystudy.api.common.web;

import com.dailystudy.api.common.response.ApiResponse;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * GET /api/public/status — 점검 모드·공지 배너 조회 (14_API목록).
 * 지금은 기동 확인용 고정값을 내려준다. 서비스 설정(AD-07) 구현 시 DB 값으로 바꾼다.
 */
@RestController
@RequestMapping("/api/public")
public class PublicStatusController {

    public record ServiceStatus(boolean maintenance, String notice, OffsetDateTime serverTime) {
    }

    @GetMapping("/status")
    public ApiResponse<ServiceStatus> status() {
        return ApiResponse.ok(new ServiceStatus(false, null, OffsetDateTime.now(ZoneId.of("Asia/Seoul"))));
    }
}
