package com.dailystudy.api.auth;

import com.dailystudy.api.auth.AuthService.Area;
import com.dailystudy.api.auth.AuthService.LoginResult;
import com.dailystudy.api.auth.AuthService.MeView;
import com.dailystudy.api.common.error.BusinessException;
import com.dailystudy.api.common.error.ErrorCode;
import com.dailystudy.api.common.permission.NoMenuCheck;
import com.dailystudy.api.common.permission.PermissionService;
import com.dailystudy.api.common.permission.PermissionService.MenuNode;
import com.dailystudy.api.common.response.ApiResponse;
import com.dailystudy.api.common.security.AuthUser;
import com.dailystudy.api.common.validation.PasswordPolicy;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 인증·공통 API (14_API목록 1장). */
@RestController
public class AuthController {

    public static final String REFRESH_COOKIE = "ds_refresh";

    public record LoginRequest(@NotBlank @Email @Size(max = 100) String email, @NotBlank String password) {
    }

    /** 액세스 토큰과 사용자 정보. 리프레시 토큰은 HttpOnly 쿠키로만 준다. */
    public record TokenResponse(String accessToken, long expiresIn, MeView user) {
    }

    public record EmailCheckResponse(String email, boolean available) {
    }

    public record StudentSignupRequest(
            @NotBlank @Size(max = 50) String name,
            @NotBlank @Email @Size(max = 100) String email,
            @NotBlank @PasswordPolicy String password,
            @NotNull @Past LocalDate birthDate,
            @NotBlank @Size(max = 100) String schoolName,
            @NotBlank @Pattern(regexp = "MIDDLE|HIGH") String schoolLevel,
            @NotBlank String grade,
            @AssertTrue(message = "이용약관과 개인정보 수집에 동의해야 합니다.") boolean termsAgreed) {
    }

    public record ParentSignupRequest(
            @NotBlank @Size(max = 50) String name,
            @NotBlank @Email @Size(max = 100) String email,
            @NotBlank @PasswordPolicy String password,
            @NotBlank @Pattern(regexp = "^01[016789]-?\\d{3,4}-?\\d{4}$", message = "휴대전화 번호 형식이 아닙니다.") String phone,
            @AssertTrue(message = "이용약관과 개인정보 수집에 동의해야 합니다.") boolean termsAgreed) {
    }

    public record VerificationRequest(@NotBlank @Email String email, @NotBlank String purpose) {
    }

    public record VerificationConfirmRequest(@NotBlank @Email String email, @NotBlank String purpose,
            @NotBlank @Pattern(regexp = "\\d{6}", message = "인증번호 6자리를 입력하세요.") String code) {
    }

    public record VerificationTokenResponse(String verificationToken) {
    }

    public record ResetPasswordRequest(@NotBlank String verificationToken, @NotBlank @PasswordPolicy String newPassword) {
    }

    public record ChangePasswordRequest(@NotBlank String currentPassword, @NotBlank @PasswordPolicy String newPassword) {
    }

    private final AuthService auth;
    private final PermissionService permissions;
    private final boolean cookieSecure;
    private final Duration refreshTtl;

    public AuthController(AuthService auth, PermissionService permissions, RefreshTokenStore refreshTokens,
            @Value("${app.auth.cookie-secure}") boolean cookieSecure) {
        this.auth = auth;
        this.permissions = permissions;
        this.cookieSecure = cookieSecure;
        this.refreshTtl = refreshTokens.ttl();
    }

    private void setRefreshCookie(HttpServletResponse response, String token, Duration maxAge) {
        ResponseCookie cookie = ResponseCookie.from(REFRESH_COOKIE, token == null ? "" : token)
                .httpOnly(true).secure(cookieSecure).sameSite("Strict").path("/api").maxAge(maxAge).build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private ApiResponse<TokenResponse> tokens(LoginResult result, HttpServletResponse response) {
        setRefreshCookie(response, result.refreshToken(), refreshTtl);
        return ApiResponse.ok(new TokenResponse(result.accessToken(), result.expiresIn(), result.user()));
    }

    @PostMapping("/api/auth/login")
    public ApiResponse<TokenResponse> login(@Valid @RequestBody LoginRequest req, HttpServletResponse response) {
        return tokens(auth.login(req.email(), req.password(), Area.USER), response);
    }

    @PostMapping("/api/admin/auth/login")
    public ApiResponse<TokenResponse> adminLogin(@Valid @RequestBody LoginRequest req, HttpServletResponse response) {
        return tokens(auth.login(req.email(), req.password(), Area.ADMIN), response);
    }

    @PostMapping("/api/auth/refresh")
    public ApiResponse<TokenResponse> refresh(@CookieValue(name = REFRESH_COOKIE, required = false) String token,
            HttpServletResponse response) {
        if (token == null || token.isBlank()) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return tokens(auth.refresh(token), response);
    }

    @PostMapping("/api/auth/logout")
    public ApiResponse<Void> logout(@CookieValue(name = REFRESH_COOKIE, required = false) String token,
            HttpServletResponse response) {
        auth.logout(token);
        setRefreshCookie(response, null, Duration.ZERO);
        return ApiResponse.ok(null, "로그아웃했습니다.");
    }

    @GetMapping("/api/auth/check-email")
    public ApiResponse<EmailCheckResponse> checkEmail(@RequestParam @Email @NotBlank String email) {
        String normalized = AuthService.normalizeEmail(email);
        return ApiResponse.ok(new EmailCheckResponse(normalized, auth.isEmailAvailable(normalized)));
    }

    @PostMapping("/api/auth/signup/student")
    public ApiResponse<AuthService.SignupResult> signupStudent(@Valid @RequestBody StudentSignupRequest req,
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey) {
        return ApiResponse.ok(auth.signupStudent(new AuthService.StudentSignup(req.name(), req.email(), req.password(),
                req.birthDate(), req.schoolName(), req.schoolLevel(), req.grade()), idempotencyKey));
    }

    @PostMapping("/api/auth/signup/parent")
    public ApiResponse<AuthService.SignupResult> signupParent(@Valid @RequestBody ParentSignupRequest req,
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey) {
        return ApiResponse.ok(auth.signupParent(
                new AuthService.ParentSignup(req.name(), req.email(), req.password(), req.phone()), idempotencyKey));
    }

    @PostMapping("/api/auth/verification")
    public ApiResponse<Void> sendVerification(@Valid @RequestBody VerificationRequest req) {
        auth.sendVerification(req.email(), req.purpose());
        return ApiResponse.ok(null, "가입된 이메일이면 인증번호를 보냈습니다.");
    }

    @PostMapping("/api/auth/verification/confirm")
    public ApiResponse<VerificationTokenResponse> confirmVerification(@Valid @RequestBody VerificationConfirmRequest req) {
        return ApiResponse.ok(new VerificationTokenResponse(auth.confirmVerification(req.email(), req.purpose(), req.code())));
    }

    @PostMapping("/api/auth/reset-password")
    public ApiResponse<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest req) {
        auth.resetPassword(req.verificationToken(), req.newPassword());
        return ApiResponse.ok(null, "비밀번호를 변경했습니다. 새 비밀번호로 로그인하세요.");
    }

    @GetMapping("/api/me")
    public ApiResponse<MeView> me(@AuthenticationPrincipal AuthUser user) {
        return ApiResponse.ok(auth.me(user.userId()));
    }

    @PutMapping("/api/me/password")
    public ApiResponse<Void> changePassword(@AuthenticationPrincipal AuthUser user,
            @Valid @RequestBody ChangePasswordRequest req, HttpServletResponse response) {
        String newRefresh = auth.changePassword(user.userId(), req.currentPassword(), req.newPassword());
        setRefreshCookie(response, newRefresh, refreshTtl);
        return ApiResponse.ok(null, "비밀번호를 변경했습니다. 다른 기기에서는 다시 로그인해야 합니다.");
    }

    @NoMenuCheck
    @GetMapping("/api/user/menus")
    public ApiResponse<List<MenuNode>> userMenus(@AuthenticationPrincipal AuthUser user) {
        return ApiResponse.ok(permissions.menuTree(user.role(), "USER"));
    }

    @NoMenuCheck
    @GetMapping("/api/admin/menus")
    public ApiResponse<List<MenuNode>> adminMenus(@AuthenticationPrincipal AuthUser user) {
        return ApiResponse.ok(permissions.menuTree(user.role(), "ADMIN"));
    }
}
