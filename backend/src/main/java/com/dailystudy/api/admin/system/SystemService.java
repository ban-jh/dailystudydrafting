package com.dailystudy.api.admin.system;

import com.dailystudy.api.admin.content.ContentService;
import com.dailystudy.api.admin.schedule.ScheduleMapper;
import com.dailystudy.api.admin.schedule.ScheduleMapper.HolidayRow;
import com.dailystudy.api.admin.system.SystemMapper.NoticeRow;
import com.dailystudy.api.auth.RefreshTokenStore;
import com.dailystudy.api.common.audit.AuditLogService;
import com.dailystudy.api.common.cache.LearningCache;
import com.dailystudy.api.common.error.BusinessException;
import com.dailystudy.api.common.error.ErrorCode;
import com.dailystudy.api.common.mail.MailService;
import com.dailystudy.api.common.security.AuthUser;
import com.dailystudy.api.common.settings.ServiceSettings;
import com.dailystudy.api.common.user.UserMapper;
import com.dailystudy.api.common.user.UserMapper.UserRow;
import java.security.SecureRandom;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** AD-07 서비스 설정·공지·감사 로그, AD-11 공휴일, AD-12 사용자 관리. */
@Service
public class SystemService {

    public record UserDetail(Long userId, String email, String name, String phone, String role, String status,
            LocalDateTime lastLoginAt, LocalDateTime createdAt, SystemMapper.StudentProfileRow studentProfile,
            List<SystemMapper.CourseRow> courses, List<SystemMapper.LinkRow> links) {
    }

    private static final Set<String> BOOLEAN_KEYS = Set.of(ServiceSettings.MAINTENANCE_MODE, ServiceSettings.SIGNUP_ENABLED);
    private static final Set<String> MIN_KEYS = Set.of(ServiceSettings.MIN_MATERIALS, ServiceSettings.MIN_CHECK_QUESTIONS,
            ServiceSettings.MIN_BASIC_QUESTIONS, ServiceSettings.MIN_ADVANCED_QUESTIONS);

    private final ServiceSettings settings;
    private final SystemMapper mapper;
    private final ScheduleMapper scheduleMapper;
    private final ContentService contents;
    private final UserMapper users;
    private final RefreshTokenStore refreshTokens;
    private final PasswordEncoder encoder;
    private final MailService mail;
    private final AuditLogService audit;
    private final LearningCache cache;

    public SystemService(ServiceSettings settings, SystemMapper mapper, ScheduleMapper scheduleMapper,
            ContentService contents, UserMapper users, RefreshTokenStore refreshTokens, PasswordEncoder encoder,
            MailService mail, AuditLogService audit, LearningCache cache) {
        this.settings = settings;
        this.mapper = mapper;
        this.scheduleMapper = scheduleMapper;
        this.contents = contents;
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.encoder = encoder;
        this.mail = mail;
        this.audit = audit;
        this.cache = cache;
    }

    // ---------------------------------------------------------------- 서비스 설정

    static String normalizeSetting(String key, String value) {
        String v = value == null ? "" : value.trim();
        if (BOOLEAN_KEYS.contains(key)) {
            if (!v.equalsIgnoreCase("true") && !v.equalsIgnoreCase("false")) {
                throw new BusinessException(ErrorCode.VALIDATION_FAILED, key + " 는 true 또는 false 입니다.");
            }
            return v.toLowerCase();
        }
        if (MIN_KEYS.contains(key)) {
            try {
                int n = Integer.parseInt(v);
                if (n < 0 || n > 50) throw new NumberFormatException();
                return Integer.toString(n);
            } catch (NumberFormatException e) {
                throw new BusinessException(ErrorCode.VALIDATION_FAILED, key + " 는 0~50 사이 숫자입니다.");
            }
        }
        if (ServiceSettings.TIMEZONE.equals(key)) {
            try {
                return ZoneId.of(v).getId();
            } catch (DateTimeException e) {
                throw new BusinessException(ErrorCode.VALIDATION_FAILED, "올바른 시간대가 아닙니다. 예) Asia/Seoul");
            }
        }
        if (v.length() > 500) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, key + " 값이 너무 깁니다.");
        }
        return v;
    }

    /** 바뀐 키만 기록한다(이력 + 감사 로그). 필수 구성 기준이 바뀌면 작성·검수 중 콘텐츠의 누락 항목을 다시 계산한다. */
    @Transactional
    public List<ServiceSettings.SettingRow> updateSettings(Map<String, String> changes, long actorId) {
        Map<String, String> normalized = new LinkedHashMap<>();
        changes.forEach((key, value) -> {
            if (!settings.exists(key)) {
                throw new BusinessException(ErrorCode.VALIDATION_FAILED, "알 수 없는 설정입니다: " + key);
            }
            normalized.put(key, normalizeSetting(key, value));
        });
        boolean minChanged = false;
        for (var e : normalized.entrySet()) {
            String before = settings.get(e.getKey(), null);
            if (settings.update(e.getKey(), e.getValue(), actorId)) {
                audit.log(actorId, AuditLogService.Actions.SETTING_CHANGE, "SERVICE_SETTING", null,
                        Map.of(e.getKey(), String.valueOf(before)), Map.of(e.getKey(), e.getValue()));
                minChanged |= MIN_KEYS.contains(e.getKey());
            }
        }
        if (minChanged) {
            mapper.findOpenPackageIds().forEach(contents::recompute);
        }
        cache.bumpGlobal();
        return settings.all();
    }

    // ---------------------------------------------------------------- 공지

    private static void checkNotice(String status, LocalDateTime startAt, LocalDateTime endAt) {
        if (!Set.of("DRAFT", "PUBLISHED", "ENDED").contains(status)) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "공지 상태는 DRAFT, PUBLISHED, ENDED 중 하나입니다.");
        }
        if (startAt != null && endAt != null && !endAt.isAfter(startAt)) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "게시 종료 일시는 시작 일시 뒤여야 합니다.");
        }
    }

    public NoticeRow notice(long id) {
        NoticeRow row = mapper.findNotice(id);
        if (row == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "공지를 찾을 수 없습니다.");
        }
        return row;
    }

    @Transactional
    public NoticeRow createNotice(String title, String body, String status, LocalDateTime startAt, LocalDateTime endAt,
            long actorId) {
        String s = status == null ? "DRAFT" : status;
        checkNotice(s, startAt, endAt);
        mapper.insertNotice(title.trim(), body, s, startAt, endAt, actorId);
        NoticeRow row = mapper.findNotice(mapper.lastInsertId());
        audit.log(actorId, AuditLogService.Actions.NOTICE_CHANGE, "NOTICE", row.noticeId(), null, Map.of("status", s, "title", row.title()));
        return row;
    }

    @Transactional
    public NoticeRow updateNotice(long id, String title, String body, String status, LocalDateTime startAt,
            LocalDateTime endAt, long actorId) {
        NoticeRow before = notice(id);
        String s = status == null ? before.status() : status;
        checkNotice(s, startAt, endAt);
        mapper.updateNotice(id, title == null ? before.title() : title.trim(), body == null ? before.body() : body, s,
                startAt, endAt, actorId);
        audit.log(actorId, AuditLogService.Actions.NOTICE_CHANGE, "NOTICE", id, Map.of("status", before.status()),
                Map.of("status", s));
        return mapper.findNotice(id);
    }

    // ---------------------------------------------------------------- 공휴일

    public List<HolidayRow> holidays(int year) {
        return scheduleMapper.findHolidays(LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31));
    }

    private static void checkHoliday(String type, String applyYn) {
        if (!Set.of("LEGAL", "TEMPORARY").contains(type)) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "공휴일 유형은 LEGAL, TEMPORARY 중 하나입니다.");
        }
        if (!Set.of("Y", "N").contains(applyYn)) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "적용 여부는 Y 또는 N 입니다.");
        }
    }

    public HolidayRow holiday(long id) {
        HolidayRow row = scheduleMapper.findHoliday(id);
        if (row == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "공휴일을 찾을 수 없습니다.");
        }
        return row;
    }

    @Transactional
    public HolidayRow createHoliday(LocalDate date, String name, String type, String applyYn, long actorId) {
        String apply = applyYn == null ? "Y" : applyYn;
        checkHoliday(type, apply);
        try {
            scheduleMapper.insertHoliday(date, name.trim(), type, apply, actorId);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.DUPLICATED, "이미 등록된 날짜입니다.");
        }
        HolidayRow row = scheduleMapper.findHolidayByDate(date);
        audit.log(actorId, AuditLogService.Actions.HOLIDAY_CHANGE, "HOLIDAY", row.holidayId(), null, row);
        cache.bumpGlobal();
        return row;
    }

    @Transactional
    public HolidayRow updateHoliday(long id, LocalDate date, String name, String type, String applyYn, long actorId) {
        HolidayRow before = holiday(id);
        LocalDate d = date == null ? before.holidayDate() : date;
        String t = type == null ? before.holidayType() : type;
        String a = applyYn == null ? before.applyYn() : applyYn;
        checkHoliday(t, a);
        try {
            scheduleMapper.updateHoliday(id, d, name == null ? before.name() : name.trim(), t, a, actorId);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.DUPLICATED, "이미 등록된 날짜입니다.");
        }
        HolidayRow after = scheduleMapper.findHoliday(id);
        audit.log(actorId, AuditLogService.Actions.HOLIDAY_CHANGE, "HOLIDAY", id, before, after);
        cache.bumpGlobal();
        return after;
    }

    @Transactional
    public void deleteHoliday(long id, long actorId) {
        HolidayRow before = holiday(id);
        scheduleMapper.deleteHoliday(id);
        audit.log(actorId, AuditLogService.Actions.HOLIDAY_CHANGE, "HOLIDAY", id, before, null);
        cache.bumpGlobal();
    }

    // ---------------------------------------------------------------- 사용자

    private UserRow user(long id) {
        UserRow row = users.findById(id);
        if (row == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "사용자를 찾을 수 없습니다.");
        }
        return row;
    }

    /** 사용자 상세. 성적(풀이 결과)은 관리자 화면에 노출하지 않는다(10_기획 제품 원칙 4). */
    public UserDetail userDetail(long id) {
        UserRow u = user(id);
        return new UserDetail(u.userId(), u.email(), u.name(), u.phone(), u.role(), u.status(), u.lastLoginAt(),
                u.createdAt(), "STUDENT".equals(u.role()) ? mapper.findStudentProfile(id) : null,
                "STUDENT".equals(u.role()) ? mapper.findCourses(id) : List.of(), mapper.findLinks(id));
    }

    /** 활성·정지. 정지하면 모든 로그인(리프레시 토큰)을 끊는다. 액세스 토큰도 매 요청 상태를 확인하므로 바로 막힌다. */
    @Transactional
    public UserDetail changeStatus(long id, String status, long actorId) {
        if (!Set.of(AuthUser.ACTIVE, AuthUser.SUSPENDED).contains(status)) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "상태는 ACTIVE 또는 SUSPENDED 입니다.");
        }
        if (id == actorId) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "자기 계정의 상태는 바꿀 수 없습니다.");
        }
        UserRow before = user(id);
        if (AuthUser.WITHDRAWN.equals(before.status())) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "탈퇴한 계정입니다.");
        }
        if (AuthUser.CONSENT_PENDING.equals(before.status()) && AuthUser.ACTIVE.equals(status)) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "동의 대기 학생은 보호자 동의로만 활성화됩니다.");
        }
        users.updateStatus(id, status, actorId);
        if (AuthUser.SUSPENDED.equals(status)) {
            refreshTokens.revokeAll(id);
        }
        audit.log(actorId, AuditLogService.Actions.USER_STATUS_CHANGE, "USER", id, Map.of("status", before.status()),
                Map.of("status", status));
        return userDetail(id);
    }

    /** 역할 변경. 학생 역할은 학생 정보가 있는 계정만 받을 수 있다. 바꾸면 모든 로그인을 끊는다. */
    @Transactional
    public UserDetail changeRole(long id, String role, long actorId) {
        if (!Set.of("STUDENT", "PARENT", "ADMIN").contains(role)) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "역할은 STUDENT, PARENT, ADMIN 중 하나입니다.");
        }
        if (id == actorId) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "자기 계정의 역할은 바꿀 수 없습니다.");
        }
        UserRow before = user(id);
        if (before.role().equals(role)) {
            return userDetail(id);
        }
        if ("STUDENT".equals(role) && users.findStudentProfile(id) == null) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "학생 정보가 없는 계정은 학생으로 바꿀 수 없습니다.");
        }
        users.updateRole(id, role, actorId);
        refreshTokens.revokeAll(id);
        audit.log(actorId, AuditLogService.Actions.USER_ROLE_CHANGE, "USER", id, Map.of("role", before.role()),
                Map.of("role", role));
        return userDetail(id);
    }

    /**
     * 비밀번호 초기화: 기존 비밀번호를 쓸 수 없게 무작위 값으로 바꾸고 모든 로그인을 끊은 뒤,
     * "비밀번호 찾기"로 새 비밀번호를 정하라는 안내 메일을 보낸다(관리자는 비밀번호를 보지 않는다).
     */
    @Transactional
    public boolean resetPassword(long id, long actorId) {
        UserRow u = user(id);
        byte[] bytes = new byte[24];
        new SecureRandom().nextBytes(bytes);
        users.updatePassword(id, encoder.encode(Base64.getEncoder().encodeToString(bytes)), actorId);
        refreshTokens.revokeAll(id);
        audit.log(actorId, AuditLogService.Actions.USER_PASSWORD_RESET, "USER", id, null, Map.of("mailSent", true));
        return mail.sendPasswordResetGuide(u.email(), u.name());
    }

    public Map<String, Object> mailResult(boolean sent) {
        Map<String, Object> m = new HashMap<>();
        m.put("mailSent", sent);
        return m;
    }
}
