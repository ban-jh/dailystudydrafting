package com.dailystudy.api.common.security;

import com.dailystudy.api.common.error.ErrorCode;
import com.dailystudy.api.common.user.UserMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Authorization: Bearer {액세스 토큰} 을 검증하고 현재 사용자를 SecurityContext 에 넣는다.
 * 토큰이 유효해도 DB 의 현재 상태를 다시 본다: 탈퇴·역할 변경은 401, 정지는 403 ACCOUNT_SUSPENDED.
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtProvider jwtProvider;
    private final UserMapper userMapper;

    public JwtAuthenticationFilter(JwtProvider jwtProvider, UserMapper userMapper) {
        this.jwtProvider = jwtProvider;
        this.userMapper = userMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            chain.doFilter(request, response);
            return;
        }
        JwtProvider.AccessClaims claims;
        try {
            claims = jwtProvider.parse(header.substring(7).trim());
        } catch (JwtProvider.ExpiredTokenException e) {
            SecurityResponses.write(response, ErrorCode.TOKEN_EXPIRED);
            return;
        } catch (JwtProvider.InvalidTokenException e) {
            SecurityResponses.write(response, ErrorCode.UNAUTHORIZED);
            return;
        }

        UserMapper.UserRow user = userMapper.findById(claims.userId());
        if (user == null || AuthUser.WITHDRAWN.equals(user.status()) || !claims.role().name().equals(user.role())) {
            SecurityResponses.write(response, ErrorCode.UNAUTHORIZED);
            return;
        }
        if (AuthUser.SUSPENDED.equals(user.status())) {
            SecurityResponses.write(response, ErrorCode.ACCOUNT_SUSPENDED);
            return;
        }

        AuthUser principal = new AuthUser(user.userId(), claims.role(), user.status(), user.name());
        var authentication = new UsernamePasswordAuthenticationToken(principal, null,
                List.of(new SimpleGrantedAuthority("ROLE_" + claims.role().name())));
        SecurityContextHolder.getContext().setAuthentication(authentication);
        try {
            chain.doFilter(request, response);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
