package com.dailystudy.api.admin.system;

import com.dailystudy.api.admin.schedule.ScheduleMapper.HolidayRow;
import com.dailystudy.api.admin.system.SystemMapper.NoticeRow;
import com.dailystudy.api.admin.system.SystemMapper.SettingHistoryRow;
import com.dailystudy.api.admin.system.SystemMapper.UserListRow;
import com.dailystudy.api.common.audit.AuditLogService;
import com.dailystudy.api.common.audit.AuditLogService.AuditLogRow;
import com.dailystudy.api.common.permission.MenuAccess;
import com.dailystudy.api.common.permission.MenuAccess.Action;
import com.dailystudy.api.common.response.ApiResponse;
import com.dailystudy.api.common.response.PageQuery;
import com.dailystudy.api.common.response.PageResponse;
import com.dailystudy.api.common.security.AuthUser;
import com.dailystudy.api.common.settings.ServiceSettings;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 관리자 시스템 API (14_API목록 6장): AD-07 설정·공지·감사 로그, AD-11 공휴일, AD-12 사용자. */
@RestController
@RequestMapping("/api/admin")
public class SystemController {

    public record SettingsRequest(@NotEmpty Map<String, String> settings) {
    }

    public record NoticeRequest(@NotBlank @Size(max = 200) String title, @NotBlank String body, String status,
            LocalDateTime startAt, LocalDateTime endAt) {
    }

    public record NoticeUpdateRequest(@Size(max = 200) String title, String body, String status,
            LocalDateTime startAt, LocalDateTime endAt) {
    }

    public record HolidayRequest(@NotNull LocalDate holidayDate, @NotBlank @Size(max = 50) String name,
            @NotBlank String holidayType, String applyYn) {
    }

    public record HolidayUpdateRequest(LocalDate holidayDate, @Size(max = 50) String name, String holidayType,
            String applyYn) {
    }

    public record StatusRequest(@NotBlank String status) {
    }

    public record RoleRequest(@NotBlank String role) {
    }

    private final SystemService system;
    private final SystemMapper mapper;
    private final ServiceSettings settings;
    private final AuditLogService.AuditMapper auditMapper;

    public SystemController(SystemService system, SystemMapper mapper, ServiceSettings settings,
            AuditLogService.AuditMapper auditMapper) {
        this.system = system;
        this.mapper = mapper;
        this.settings = settings;
        this.auditMapper = auditMapper;
    }

    // ---------------------------------------------------------------- AD-07 설정

    @MenuAccess("AD-07")
    @GetMapping("/settings")
    public ApiResponse<List<ServiceSettings.SettingRow>> settings() {
        settings.reload();
        return ApiResponse.ok(settings.all());
    }

    /** 바꿀 키만 보낸다. 예) {"settings": {"MAINTENANCE_MODE": "true"}} */
    @MenuAccess(value = "AD-07", action = Action.UPDATE)
    @PutMapping("/settings")
    public ApiResponse<List<ServiceSettings.SettingRow>> updateSettings(@AuthenticationPrincipal AuthUser user,
            @Valid @RequestBody SettingsRequest req) {
        return ApiResponse.ok(system.updateSettings(req.settings(), user.userId()));
    }

    @MenuAccess("AD-07")
    @GetMapping("/settings/history")
    public ApiResponse<PageResponse<SettingHistoryRow>> settingHistory(@RequestParam(required = false) String settingKey,
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
        PageQuery q = PageQuery.of(page, size);
        return ApiResponse.ok(PageResponse.of(mapper.findSettingHistory(settingKey, q.limit(), q.offset()),
                mapper.countSettingHistory(settingKey), q));
    }

    // ---------------------------------------------------------------- AD-07 공지

    @MenuAccess("AD-07")
    @GetMapping("/notices")
    public ApiResponse<PageResponse<NoticeRow>> notices(@RequestParam(required = false) String status,
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
        PageQuery q = PageQuery.of(page, size);
        return ApiResponse.ok(PageResponse.of(mapper.findNotices(status, q.limit(), q.offset()), mapper.countNotices(status), q));
    }

    @MenuAccess("AD-07")
    @GetMapping("/notices/{id}")
    public ApiResponse<NoticeRow> notice(@PathVariable long id) {
        return ApiResponse.ok(system.notice(id));
    }

    @MenuAccess(value = "AD-07", action = Action.CREATE)
    @PostMapping("/notices")
    public ApiResponse<NoticeRow> createNotice(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody NoticeRequest req) {
        return ApiResponse.ok(system.createNotice(req.title(), req.body(), req.status(), req.startAt(), req.endAt(), user.userId()));
    }

    /** 게시는 status=PUBLISHED, 종료는 status=ENDED. */
    @MenuAccess(value = "AD-07", action = Action.UPDATE)
    @PutMapping("/notices/{id}")
    public ApiResponse<NoticeRow> updateNotice(@AuthenticationPrincipal AuthUser user, @PathVariable long id,
            @Valid @RequestBody NoticeUpdateRequest req) {
        return ApiResponse.ok(system.updateNotice(id, req.title(), req.body(), req.status(), req.startAt(), req.endAt(),
                user.userId()));
    }

    // ---------------------------------------------------------------- AD-07 감사 로그

    @MenuAccess("AD-07")
    @GetMapping("/audit-logs")
    public ApiResponse<PageResponse<AuditLogRow>> auditLogs(@RequestParam(required = false) Long actorId,
            @RequestParam(required = false) String targetType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
        PageQuery q = PageQuery.of(page, size);
        return ApiResponse.ok(PageResponse.of(auditMapper.search(actorId, targetType, from, to, q.limit(), q.offset()),
                auditMapper.count(actorId, targetType, from, to), q));
    }

    // ---------------------------------------------------------------- AD-11 공휴일

    @MenuAccess("AD-11")
    @GetMapping("/holidays")
    public ApiResponse<List<HolidayRow>> holidays(@RequestParam int year) {
        return ApiResponse.ok(system.holidays(year));
    }

    @MenuAccess(value = "AD-11", action = Action.CREATE)
    @PostMapping("/holidays")
    public ApiResponse<HolidayRow> createHoliday(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody HolidayRequest req) {
        return ApiResponse.ok(system.createHoliday(req.holidayDate(), req.name(), req.holidayType(), req.applyYn(), user.userId()));
    }

    @MenuAccess(value = "AD-11", action = Action.UPDATE)
    @PutMapping("/holidays/{id}")
    public ApiResponse<HolidayRow> updateHoliday(@AuthenticationPrincipal AuthUser user, @PathVariable long id,
            @Valid @RequestBody HolidayUpdateRequest req) {
        return ApiResponse.ok(system.updateHoliday(id, req.holidayDate(), req.name(), req.holidayType(), req.applyYn(),
                user.userId()));
    }

    @MenuAccess(value = "AD-11", action = Action.DELETE)
    @DeleteMapping("/holidays/{id}")
    public ApiResponse<Void> deleteHoliday(@AuthenticationPrincipal AuthUser user, @PathVariable long id) {
        system.deleteHoliday(id, user.userId());
        return ApiResponse.ok(null, "삭제했습니다.");
    }

    // ---------------------------------------------------------------- AD-12 사용자

    @MenuAccess("AD-12")
    @GetMapping("/users")
    public ApiResponse<PageResponse<UserListRow>> users(@RequestParam(required = false) String keyword,
            @RequestParam(required = false) String role, @RequestParam(required = false) String status,
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
        PageQuery q = PageQuery.of(page, size);
        return ApiResponse.ok(PageResponse.of(mapper.findUsers(keyword, role, status, q.limit(), q.offset()),
                mapper.countUsers(keyword, role, status), q));
    }

    @MenuAccess("AD-12")
    @GetMapping("/users/{id}")
    public ApiResponse<SystemService.UserDetail> user(@PathVariable long id) {
        return ApiResponse.ok(system.userDetail(id));
    }

    @MenuAccess(value = "AD-12", action = Action.UPDATE)
    @PutMapping("/users/{id}/status")
    public ApiResponse<SystemService.UserDetail> changeStatus(@AuthenticationPrincipal AuthUser user, @PathVariable long id,
            @Valid @RequestBody StatusRequest req) {
        return ApiResponse.ok(system.changeStatus(id, req.status(), user.userId()));
    }

    @MenuAccess(value = "AD-12", action = Action.UPDATE)
    @PutMapping("/users/{id}/role")
    public ApiResponse<SystemService.UserDetail> changeRole(@AuthenticationPrincipal AuthUser user, @PathVariable long id,
            @Valid @RequestBody RoleRequest req) {
        return ApiResponse.ok(system.changeRole(id, req.role(), user.userId()));
    }

    @MenuAccess(value = "AD-12", action = Action.UPDATE)
    @PostMapping("/users/{id}/password-reset")
    public ApiResponse<Map<String, Object>> resetPassword(@AuthenticationPrincipal AuthUser user, @PathVariable long id) {
        boolean sent = system.resetPassword(id, user.userId());
        return ApiResponse.ok(system.mailResult(sent),
                sent ? "비밀번호 재설정 안내 메일을 보냈습니다." : "비밀번호는 초기화했지만 메일 발송에 실패했습니다.");
    }
}
