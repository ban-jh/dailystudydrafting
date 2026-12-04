package com.dailystudy.api.common.permission;

import com.dailystudy.api.common.error.BusinessException;
import com.dailystudy.api.common.error.ErrorCode;
import com.dailystudy.api.common.security.AuthUser;
import com.dailystudy.api.common.security.Role;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 권한 2단계(메뉴 권한)와 계정 상태(동의 대기) 검사.
 * /api/user/**, /api/admin/** 컨트롤러 메서드는 {@link MenuAccess} 또는 {@link NoMenuCheck} 가 있어야 한다.
 */
@Component
public class PermissionInterceptor implements HandlerInterceptor {

    private final PermissionService permissions;

    public PermissionInterceptor(PermissionService permissions) {
        this.permissions = permissions;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod method)) {
            return true;
        }
        String uri = request.getRequestURI();
        boolean protectedArea = uri.startsWith("/api/user/")
                || (uri.startsWith("/api/admin/") && !uri.startsWith("/api/admin/auth/"));
        if (!protectedArea) {
            return true;
        }
        AuthUser user = currentUser();
        if (user == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }

        if (user.role() == Role.STUDENT && user.isConsentPending()
                && uri.startsWith("/api/user/student/")
                && !method.hasMethodAnnotation(AllowConsentPending.class)) {
            throw new BusinessException(ErrorCode.CONSENT_REQUIRED);
        }

        if (method.hasMethodAnnotation(NoMenuCheck.class)) {
            return true;
        }
        MenuAccess access = method.getMethodAnnotation(MenuAccess.class);
        if (access == null || !permissions.allows(user.role(), access.value(), access.action())) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return true;
    }

    private static AuthUser currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getPrincipal() instanceof AuthUser u ? u : null;
    }
}
