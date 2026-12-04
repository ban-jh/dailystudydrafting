package com.dailystudy.api.admin.schedule;

import com.dailystudy.api.admin.schedule.ScheduleMapper.SchedulableRow;
import com.dailystudy.api.common.permission.MenuAccess;
import com.dailystudy.api.common.permission.MenuAccess.Action;
import com.dailystudy.api.common.response.ApiResponse;
import com.dailystudy.api.common.security.AuthUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 관리자 스케줄 API (14_API목록 5장, AD-06). */
@RestController
@RequestMapping("/api/admin")
public class ScheduleController {

    public record SaveRequest(@Pattern(regexp = "MIDDLE|HIGH") String schoolLevel, @NotBlank String grade,
            @Pattern(regexp = "([01]\\d|2[0-3]):[0-5]\\d", message = "공개 시간은 HH:mm 형식입니다.") String publishTime,
            @NotNull List<Long> chapterIds) {
    }

    /** 409 응답에 스케줄에 넣을 수 없는 챕터 ID 를 data 로 함께 준다. */
    public record NotSchedulableBody(boolean success, String error, String message, List<Long> data) {
    }

    private final ScheduleService schedules;

    public ScheduleController(ScheduleService schedules) {
        this.schedules = schedules;
    }

    @ExceptionHandler(ScheduleService.NotSchedulableException.class)
    public ResponseEntity<NotSchedulableBody> notSchedulable(ScheduleService.NotSchedulableException e) {
        return ResponseEntity.status(409).body(new NotSchedulableBody(false, "INVALID_STATE", e.getMessage(), e.chapterIds()));
    }

    @MenuAccess("AD-06")
    @GetMapping("/schedules")
    public ApiResponse<ScheduleService.MonthView> month(@RequestParam String month,
            @RequestParam(required = false) String schoolLevel, @RequestParam String grade) {
        return ApiResponse.ok(schedules.month(month, schoolLevel, grade));
    }

    @MenuAccess("AD-06")
    @GetMapping("/schedules/{date}")
    public ApiResponse<ScheduleService.DayView> day(@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) String schoolLevel, @RequestParam String grade) {
        return ApiResponse.ok(schedules.day(date, schoolLevel, grade));
    }

    @MenuAccess(value = "AD-06", action = Action.UPDATE)
    @PutMapping("/schedules/{date}")
    public ApiResponse<ScheduleService.DayView> save(@AuthenticationPrincipal AuthUser user,
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date, @Valid @RequestBody SaveRequest req) {
        LocalTime time = req.publishTime() == null ? null : LocalTime.parse(req.publishTime());
        return ApiResponse.ok(schedules.save(date,
                new ScheduleService.SaveInput(req.schoolLevel(), req.grade(), time, req.chapterIds()), user.userId()));
    }

    @MenuAccess(value = "AD-06", action = Action.UPDATE)
    @PostMapping("/schedules/{scheduleDayId}/publish")
    public ApiResponse<ScheduleService.DayView> publish(@AuthenticationPrincipal AuthUser user, @PathVariable long scheduleDayId) {
        return ApiResponse.ok(schedules.publish(scheduleDayId, user.userId()));
    }

    @MenuAccess(value = "AD-06", action = Action.UPDATE)
    @PostMapping("/schedules/{scheduleDayId}/cancel")
    public ApiResponse<ScheduleService.DayView> cancel(@AuthenticationPrincipal AuthUser user, @PathVariable long scheduleDayId) {
        return ApiResponse.ok(schedules.cancel(scheduleDayId, user.userId()));
    }

    @MenuAccess("AD-06")
    @GetMapping("/schedulable-contents")
    public ApiResponse<List<SchedulableRow>> schedulable(@RequestParam(required = false) String grade,
            @RequestParam(required = false) Long subjectId, @RequestParam(required = false) Long textbookId,
            @RequestParam(required = false) String keyword) {
        return ApiResponse.ok(schedules.schedulable(grade, subjectId, textbookId, keyword));
    }

    /** textbookIds: 쉼표로 구분한 교과서 ID. 비우면 공통 챕터만 보인다. */
    @MenuAccess("AD-06")
    @GetMapping("/schedules/{scheduleDayId}/preview")
    public ApiResponse<ScheduleService.PreviewView> preview(@PathVariable long scheduleDayId,
            @RequestParam(required = false) String textbookIds) {
        List<Long> ids = textbookIds == null || textbookIds.isBlank() ? List.of()
                : Arrays.stream(textbookIds.split(",")).map(String::trim).filter(s -> !s.isEmpty()).map(Long::valueOf).toList();
        return ApiResponse.ok(schedules.preview(scheduleDayId, ids));
    }
}
