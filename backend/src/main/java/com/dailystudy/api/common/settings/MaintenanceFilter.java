package com.dailystudy.api.common.settings;

import com.dailystudy.api.common.error.ErrorCode;
import com.dailystudy.api.common.security.AuthUser;
import com.dailystudy.api.common.security.Role;
import com.dailystudy.api.common.security.SecurityResponses;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 점검 모드(MAINTENANCE_MODE=true)이면 학생·학부모 API 와 로그인·가입에 503 MAINTENANCE 를 준다.
 * 관리자 API·관리자 로그인·공개 API(/api/public: 점검 안내 표시용)는 그대로 열어 둔다.
 */
public class MaintenanceFilter extends OncePerRequestFilter {

    private final ServiceSettings settings;

    public MaintenanceFilter(ServiceSettings settings) {
        this.settings = settings;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (blocked(request.getRequestURI()) && settings.bool(ServiceSettings.MAINTENANCE_MODE)) {
            SecurityResponses.write(response, ErrorCode.MAINTENANCE);
            return;
        }
        chain.doFilter(request, response);
    }

    private boolean blocked(String uri) {
        if (uri.startsWith("/api/user/") || uri.startsWith("/api/auth/")) {
            return true;
        }
        if (uri.equals("/api/me") || uri.startsWith("/api/me/")) {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            return !(auth != null && auth.getPrincipal() instanceof AuthUser u && u.role() == Role.ADMIN);
        }
        return false;
    }
}
