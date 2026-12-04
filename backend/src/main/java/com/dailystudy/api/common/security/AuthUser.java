package com.dailystudy.api.common.security;

/**
 * 인증된 사용자. JWT 필터가 매 요청 DB 의 현재 역할·상태로 만든다(정지·역할 변경이 바로 반영된다).
 * 컨트롤러에서는 {@code @AuthenticationPrincipal AuthUser user} 로 받는다.
 */
public record AuthUser(long userId, Role role, String status, String name) {

    public static final String ACTIVE = "ACTIVE";
    public static final String CONSENT_PENDING = "CONSENT_PENDING";
    public static final String SUSPENDED = "SUSPENDED";
    public static final String WITHDRAWN = "WITHDRAWN";

    public boolean isConsentPending() {
        return CONSENT_PENDING.equals(status);
    }
}
