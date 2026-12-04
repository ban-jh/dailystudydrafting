package com.dailystudy.api.common.security;

import com.dailystudy.api.common.error.ErrorCode;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** 시큐리티 필터 단계(컨트롤러 밖)에서 공통 응답 JSON을 쓴다. 메시지는 고정 문구라 직접 직렬화한다. */
public final class SecurityResponses {

    private SecurityResponses() {
    }

    public static void write(HttpServletResponse response, ErrorCode code) throws IOException {
        response.setStatus(code.status().value());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("application/json");
        response.getWriter().write("{\"success\":false,\"error\":\"" + code.name()
                + "\",\"message\":\"" + code.defaultMessage() + "\"}");
    }
}
