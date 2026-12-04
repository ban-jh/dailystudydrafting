package com.dailystudy.api.auth;

import com.dailystudy.api.common.audit.AuditLogService;
import com.dailystudy.api.common.error.BusinessException;
import com.dailystudy.api.common.error.ErrorCode;
import com.dailystudy.api.common.mail.MailService;
import com.dailystudy.api.common.security.AuthUser;
import com.dailystudy.api.common.security.JwtProvider;
import com.dailystudy.api.common.security.Role;
import com.dailystudy.api.common.settings.ServiceSettings;
import com.dailystudy.api.common.user.UserMapper;
import com.dailystudy.api.common.user.UserMapper.UserRow;
import java.time.Duration;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;
import java.util.Locale;
import java.util.Set;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    /** 로그인 결과. refreshToken 은 컨트롤러가 쿠키로만 내려보낸다. */
    public record LoginResult(String accessToken, long expiresIn, String refreshToken, MeView user) {
    }

    public record MeView(long userId, String email, String name, String role, String status) {
        static MeView of(UserRow u) {
            return new MeView(u.userId(), u.email(), u.name(), u.role(), u.status());
        }
    }

    public record StudentSignup(String name, String email, String password, LocalDate birthDate, String schoolName,
            String schoolLevel, String grade) {
    }

    public record ParentSignup(String name, String email, String password, String phone) {
    }

    public record SignupResult(long userId, String status) {
    }

    public enum Area { USER, ADMIN }

    private static final Set<String> GRADES = Set.of("MIDDLE_1", "MIDDLE_2", "MIDDLE_3", "HIGH_1", "HIGH_2", "HIGH_3");
    private static final String INVALID_LOGIN = "이메일 또는 비밀번호가 올바르지 않습니다.";

    private final UserMapper users;
    private final PasswordEncoder encoder;
    private final JwtProvider jwt;
    private final RefreshTokenStore refreshTokens;
    private final LoginAttemptGuard loginGuard;
    private final VerificationService verification;
    private final MailService mail;
    private final ServiceSettings settings;
    private final AuditLogService audit;
    private final StringRedisTemplate redis;

    public AuthService(UserMapper users, PasswordEncoder encoder, JwtProvider jwt, RefreshTokenStore refreshTokens,
            LoginAttemptGuard loginGuard, VerificationService verification, MailService mail, ServiceSettings settings,
            AuditLogService audit, StringRedisTemplate redis) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        this.refreshTokens = refreshTokens;
        this.loginGuard = loginGuard;
        this.verification = verification;
        this.mail = mail;
        this.settings = settings;
        this.audit = audit;
        this.redis = redis;
    }

    public static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    /** 학생·학부모 로그인(USER)과 관리자 로그인(ADMIN)은 서로의 계정을 받지 않는다. */
    public LoginResult login(String rawEmail, String password, Area area) {
        String email = normalizeEmail(rawEmail);
        loginGuard.checkNotLocked(email);
        UserRow user = users.findByLoginId(email);
        boolean roleMatches = user != null && (area == Area.ADMIN
                ? Role.ADMIN.name().equals(user.role())
                : !Role.ADMIN.name().equals(user.role()));
        if (user == null || !roleMatches || AuthUser.WITHDRAWN.equals(user.status())
                || !encoder.matches(password, user.passwordHash())) {
            if (loginGuard.recordFailure(email)) {
                throw new BusinessException(ErrorCode.LOGIN_LOCKED);
            }
            throw new BusinessException(ErrorCode.UNAUTHORIZED, INVALID_LOGIN);
        }
        if (AuthUser.SUSPENDED.equals(user.status())) {
            throw new BusinessException(ErrorCode.ACCOUNT_SUSPENDED);
        }
        loginGuard.reset(email);
        users.touchLastLogin(user.userId());
        if (area == Area.ADMIN) {
            audit.log(user.userId(), AuditLogService.Actions.ADMIN_LOGIN, "USER", user.userId(), null, null);
        }
        return issueTokens(user);
    }

    private LoginResult issueTokens(UserRow user) {
        Role role = Role.valueOf(user.role());
        return new LoginResult(jwt.issue(user.userId(), role), jwt.accessTtlSeconds(),
                refreshTokens.issue(user.userId()), MeView.of(user));
    }

    /** 리프레시 토큰으로 새 토큰 쌍을 준다. 쓴 토큰은 폐기한다(회전). */
    public LoginResult refresh(String refreshToken) {
        long userId = refreshTokens.find(refreshToken)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
        refreshTokens.revoke(refreshToken);
        UserRow user = users.findById(userId);
        if (user == null || AuthUser.WITHDRAWN.equals(user.status())) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        if (AuthUser.SUSPENDED.equals(user.status())) {
            refreshTokens.revokeAll(userId);
            throw new BusinessException(ErrorCode.ACCOUNT_SUSPENDED);
        }
        return issueTokens(user);
    }

    public void logout(String refreshToken) {
        refreshTokens.revoke(refreshToken);
    }

    public boolean isEmailAvailable(String rawEmail) {
        return !users.existsByEmail(normalizeEmail(rawEmail));
    }

    private void requireSignupEnabled() {
        if (!settings.bool(ServiceSettings.SIGNUP_ENABLED)) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "현재 회원가입을 받지 않습니다.");
        }
    }

    /**
     * 같은 Idempotency-Key 로 다시 온 가입 요청은 처음 결과를 돌려준다(10분).
     * 키가 없어도 이메일 중복은 DUPLICATED 로 막힌다.
     */
    private SignupResult idempotent(String key, java.util.function.Supplier<SignupResult> action) {
        if (key == null || key.isBlank()) {
            return action.get();
        }
        String redisKey = "idem:signup:" + key;
        String previous = redis.opsForValue().get(redisKey);
        if (previous != null) {
            String[] parts = previous.split(":");
            return new SignupResult(Long.parseLong(parts[0]), parts[1]);
        }
        SignupResult result = action.get();
        redis.opsForValue().set(redisKey, result.userId() + ":" + result.status(), Duration.ofMinutes(10));
        return result;
    }

    @Transactional
    public SignupResult signupStudent(StudentSignup req, String idempotencyKey) {
        requireSignupEnabled();
        if (!GRADES.contains(req.grade()) || !req.grade().startsWith(req.schoolLevel() + "_")) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "학교급과 학년이 맞지 않습니다.");
        }
        LocalDate today = LocalDate.now(zone());
        if (!req.birthDate().isBefore(today)) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "생년월일을 확인하세요.");
        }
        return idempotent(idempotencyKey, () -> {
            String status = Period.between(req.birthDate(), today).getYears() < 14
                    ? AuthUser.CONSENT_PENDING : AuthUser.ACTIVE;
            long userId = insertUser(req.email(), req.password(), req.name(), null, Role.STUDENT, status);
            users.insertStudentProfile(new UserMapper.StudentProfileRow(userId, req.birthDate(), req.schoolName().trim(),
                    req.schoolLevel(), req.grade()));
            return new SignupResult(userId, status);
        });
    }

    @Transactional
    public SignupResult signupParent(ParentSignup req, String idempotencyKey) {
        requireSignupEnabled();
        return idempotent(idempotencyKey, () -> {
            long userId = insertUser(req.email(), req.password(), req.name(), req.phone(), Role.PARENT, AuthUser.ACTIVE);
            return new SignupResult(userId, AuthUser.ACTIVE);
        });
    }

    private long insertUser(String rawEmail, String password, String name, String phone, Role role, String status) {
        String email = normalizeEmail(rawEmail);
        if (users.existsByEmail(email)) {
            throw new BusinessException(ErrorCode.DUPLICATED, "이미 가입된 이메일입니다.");
        }
        UserMapper.NewUser user = new UserMapper.NewUser();
        user.email = email;
        user.passwordHash = encoder.encode(password);
        user.name = name.trim();
        user.phone = phone == null ? null : phone.trim();
        user.role = role.name();
        user.status = status;
        try {
            users.insert(user);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.DUPLICATED, "이미 가입된 이메일입니다.");
        }
        return user.userId;
    }

    /** 가입 여부를 드러내지 않도록 결과는 항상 같다. 가입된 활성 계정일 때만 메일을 보낸다. */
    public void sendVerification(String rawEmail, String purpose) {
        if (!VerificationService.PURPOSE_RESET_PASSWORD.equals(purpose)) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "지원하지 않는 인증 목적입니다.");
        }
        String email = normalizeEmail(rawEmail);
        String code = verification.issueCode(purpose, email);
        UserRow user = users.findByLoginId(email);
        if (user != null && !AuthUser.WITHDRAWN.equals(user.status())) {
            mail.sendVerificationCode(email, code);
        }
    }

    public String confirmVerification(String rawEmail, String purpose, String code) {
        return verification.confirm(purpose, normalizeEmail(rawEmail), code);
    }

    @Transactional
    public void resetPassword(String token, String newPassword) {
        String email = verification.consumeToken(VerificationService.PURPOSE_RESET_PASSWORD, token)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_STATE, "인증이 만료되었습니다. 처음부터 다시 진행해 주세요."));
        UserRow user = users.findByLoginId(email);
        if (user == null || AuthUser.WITHDRAWN.equals(user.status())) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "인증이 만료되었습니다. 처음부터 다시 진행해 주세요.");
        }
        users.updatePassword(user.userId(), encoder.encode(newPassword), user.userId());
        refreshTokens.revokeAll(user.userId());
        loginGuard.reset(email);
    }

    public MeView me(long userId) {
        return MeView.of(users.findById(userId));
    }

    /** 비밀번호를 바꾸면 모든 로그인을 끊고, 지금 기기에는 새 리프레시 토큰을 준다. */
    @Transactional
    public String changePassword(long userId, String currentPassword, String newPassword) {
        UserRow user = users.findById(userId);
        if (!encoder.matches(currentPassword, user.passwordHash())) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "현재 비밀번호가 올바르지 않습니다.");
        }
        if (encoder.matches(newPassword, user.passwordHash())) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "현재 비밀번호와 다른 비밀번호를 입력하세요.");
        }
        users.updatePassword(userId, encoder.encode(newPassword), userId);
        refreshTokens.revokeAll(userId);
        return refreshTokens.issue(userId);
    }

    private ZoneId zone() {
        return ZoneId.of(settings.get(ServiceSettings.TIMEZONE, "Asia/Seoul"));
    }
}
