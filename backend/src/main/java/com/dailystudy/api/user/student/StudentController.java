package com.dailystudy.api.user.student;

import com.dailystudy.api.common.permission.AllowConsentPending;
import com.dailystudy.api.common.permission.MenuAccess;
import com.dailystudy.api.common.permission.MenuAccess.Action;
import com.dailystudy.api.common.response.ApiResponse;
import com.dailystudy.api.common.response.PageQuery;
import com.dailystudy.api.common.response.PageResponse;
import com.dailystudy.api.common.security.AuthUser;
import com.dailystudy.api.user.student.StudentMapper.OpenChapterRow;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 학생 API (14_API목록 2장, ST-01~08). 모든 데이터는 로그인한 학생 본인 범위로 묶인다. */
@RestController
@RequestMapping("/api/user/student")
public class StudentController {

    public record CheckAnswersRequest(@NotNull List<StudyService.AnswerInput> answers) {
    }

    public record SubmitRequest(@NotBlank @Pattern(regexp = "BASIC|ADVANCED") String set, Long packageId,
            @NotNull List<StudyService.AnswerInput> answers, Long scheduleItemId) {
    }

    public record ProfileRequest(@NotBlank @Size(max = 50) String name, @NotBlank @Size(max = 100) String schoolName,
            @NotBlank @Pattern(regexp = "MIDDLE|HIGH") String schoolLevel, @NotBlank String grade) {
    }

    public record EventRequest(@NotBlank String eventType, @NotBlank @Size(max = 100) String title,
            @NotNull LocalDate startDate, @NotNull LocalDate endDate, List<Long> subjectIds) {
        StudentCalendarService.EventInput toInput() {
            return new StudentCalendarService.EventInput(eventType, title, startDate, endDate, subjectIds);
        }
    }

    public record MoveRequest(@NotNull LocalDate movedDate) {
    }

    private final StudyService study;
    private final StudentAccountService account;
    private final StudentCalendarService calendar;

    public StudentController(StudyService study, StudentAccountService account, StudentCalendarService calendar) {
        this.study = study;
        this.account = account;
        this.calendar = calendar;
    }

    // ---------------------------------------------------------------- 학습

    /** 동의 대기 학생도 부르며, 오류 대신 state=CONSENT_PENDING 을 받는다. */
    @AllowConsentPending
    @MenuAccess("ST-01")
    @GetMapping("/today")
    public ApiResponse<StudyService.TodayView> today(@AuthenticationPrincipal AuthUser user) {
        return ApiResponse.ok(study.today(user));
    }

    @MenuAccess("ST-02")
    @GetMapping("/subjects")
    public ApiResponse<List<StudyService.SubjectView>> subjects(@AuthenticationPrincipal AuthUser user) {
        return ApiResponse.ok(study.subjects(user.userId()));
    }

    @MenuAccess("ST-02")
    @GetMapping("/subjects/{subjectId}/chapters")
    public ApiResponse<List<OpenChapterRow>> chapters(@AuthenticationPrincipal AuthUser user, @PathVariable long subjectId) {
        return ApiResponse.ok(study.chapters(user.userId(), subjectId));
    }

    @MenuAccess("ST-03")
    @GetMapping("/chapters/{chapterId}")
    public ApiResponse<StudyService.ChapterView> chapter(@AuthenticationPrincipal AuthUser user, @PathVariable long chapterId,
            @RequestParam(name = "item", required = false) Long scheduleItemId) {
        return ApiResponse.ok(study.chapter(user.userId(), chapterId, scheduleItemId));
    }

    @MenuAccess("ST-03")
    @PostMapping("/chapters/{chapterId}/check-answers")
    public ApiResponse<List<StudyService.CheckResult>> checkAnswers(@AuthenticationPrincipal AuthUser user,
            @PathVariable long chapterId, @Valid @RequestBody CheckAnswersRequest req) {
        return ApiResponse.ok(study.checkAnswers(user.userId(), chapterId, req.answers()));
    }

    @MenuAccess("ST-04")
    @GetMapping("/chapters/{chapterId}/questions")
    public ApiResponse<StudyService.QuestionSetView> questions(@AuthenticationPrincipal AuthUser user,
            @PathVariable long chapterId, @RequestParam String set) {
        return ApiResponse.ok(study.questions(user.userId(), chapterId, set));
    }

    @MenuAccess(value = "ST-04", action = Action.CREATE)
    @PostMapping("/chapters/{chapterId}/attempts")
    public ApiResponse<StudyService.SubmitResult> submit(@AuthenticationPrincipal AuthUser user, @PathVariable long chapterId,
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody SubmitRequest req) {
        return ApiResponse.ok(study.submit(user.userId(), chapterId, req.set(), req.packageId(), req.answers(),
                req.scheduleItemId(), idempotencyKey));
    }

    @MenuAccess("ST-06")
    @GetMapping("/attempts")
    public ApiResponse<PageResponse<StudyService.AttemptListItem>> attempts(@AuthenticationPrincipal AuthUser user,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long subjectId, @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return ApiResponse.ok(study.attempts(user.userId(), from, to, subjectId, PageQuery.of(page, size)));
    }

    @MenuAccess("ST-05")
    @GetMapping("/attempts/{attemptId}")
    public ApiResponse<StudyService.AttemptDetail> attempt(@AuthenticationPrincipal AuthUser user, @PathVariable long attemptId) {
        return ApiResponse.ok(study.attempt(user.userId(), attemptId));
    }

    // ---------------------------------------------------------------- 학생 정보·수강 과목 (동의 대기 허용)

    @AllowConsentPending
    @MenuAccess("ST-07")
    @GetMapping("/profile")
    public ApiResponse<StudentAccountService.ProfileView> profile(@AuthenticationPrincipal AuthUser user) {
        return ApiResponse.ok(account.profile(user.userId()));
    }

    @AllowConsentPending
    @MenuAccess(value = "ST-07", action = Action.UPDATE)
    @PutMapping("/profile")
    public ApiResponse<StudentAccountService.ProfileUpdateResult> updateProfile(@AuthenticationPrincipal AuthUser user,
            @Valid @RequestBody ProfileRequest req) {
        return ApiResponse.ok(account.updateProfile(user.userId(), req.name(), req.schoolName(), req.schoolLevel(), req.grade()));
    }

    @AllowConsentPending
    @MenuAccess("ST-07")
    @GetMapping("/course-options")
    public ApiResponse<List<StudentAccountService.CourseOption>> courseOptions(@AuthenticationPrincipal AuthUser user) {
        return ApiResponse.ok(account.courseOptions(user.userId()));
    }

    @AllowConsentPending
    @MenuAccess("ST-07")
    @GetMapping("/courses")
    public ApiResponse<List<StudentAccountService.CourseView>> courses(@AuthenticationPrincipal AuthUser user) {
        return ApiResponse.ok(account.courses(user.userId()));
    }

    /** body: [{subjectId, textbookId}] — 수강 과목 전체를 이 목록으로 바꾼다. */
    @AllowConsentPending
    @MenuAccess(value = "ST-07", action = Action.UPDATE)
    @PutMapping("/courses")
    public ApiResponse<List<StudentAccountService.CourseView>> saveCourses(@AuthenticationPrincipal AuthUser user,
            @RequestBody @NotNull List<StudentAccountService.CourseInput> courses) {
        return ApiResponse.ok(account.saveCourses(user.userId(), courses));
    }

    @AllowConsentPending
    @MenuAccess(value = "ST-07", action = Action.CREATE)
    @PostMapping("/link-code")
    public ApiResponse<StudentAccountService.LinkCodeView> linkCode(@AuthenticationPrincipal AuthUser user) {
        return ApiResponse.ok(account.issueLinkCode(user.userId()));
    }

    @AllowConsentPending
    @MenuAccess("ST-07")
    @GetMapping("/guardians")
    public ApiResponse<List<StudentAccountService.GuardianView>> guardians(@AuthenticationPrincipal AuthUser user) {
        return ApiResponse.ok(account.guardians(user.userId()));
    }

    @AllowConsentPending
    @MenuAccess(value = "ST-07", action = Action.UPDATE)
    @PostMapping("/guardians/{linkId}/approve")
    public ApiResponse<List<StudentAccountService.GuardianView>> approve(@AuthenticationPrincipal AuthUser user,
            @PathVariable long linkId) {
        return ApiResponse.ok(account.approve(user.userId(), linkId));
    }

    @AllowConsentPending
    @MenuAccess(value = "ST-07", action = Action.UPDATE)
    @PostMapping("/guardians/{linkId}/reject")
    public ApiResponse<List<StudentAccountService.GuardianView>> reject(@AuthenticationPrincipal AuthUser user,
            @PathVariable long linkId) {
        return ApiResponse.ok(account.reject(user.userId(), linkId));
    }

    @AllowConsentPending
    @MenuAccess(value = "ST-07", action = Action.DELETE)
    @DeleteMapping("/guardians/{linkId}")
    public ApiResponse<List<StudentAccountService.GuardianView>> unlink(@AuthenticationPrincipal AuthUser user,
            @PathVariable long linkId) {
        return ApiResponse.ok(account.unlink(user.userId(), linkId));
    }

    // ---------------------------------------------------------------- 학습 일정

    @MenuAccess("ST-08")
    @GetMapping("/calendar")
    public ApiResponse<StudentCalendarService.CalendarView> calendar(@AuthenticationPrincipal AuthUser user,
            @RequestParam String month) {
        return ApiResponse.ok(calendar.calendar(user.userId(), month));
    }

    @MenuAccess(value = "ST-08", action = Action.CREATE)
    @PostMapping("/events")
    public ApiResponse<StudentCalendarService.EventView> createEvent(@AuthenticationPrincipal AuthUser user,
            @Valid @RequestBody EventRequest req) {
        return ApiResponse.ok(calendar.createEvent(user.userId(), req.toInput()));
    }

    @MenuAccess(value = "ST-08", action = Action.UPDATE)
    @PutMapping("/events/{eventId}")
    public ApiResponse<StudentCalendarService.EventView> updateEvent(@AuthenticationPrincipal AuthUser user,
            @PathVariable long eventId, @Valid @RequestBody EventRequest req) {
        return ApiResponse.ok(calendar.updateEvent(user.userId(), eventId, req.toInput()));
    }

    @MenuAccess(value = "ST-08", action = Action.DELETE)
    @DeleteMapping("/events/{eventId}")
    public ApiResponse<Void> deleteEvent(@AuthenticationPrincipal AuthUser user, @PathVariable long eventId) {
        calendar.deleteEvent(user.userId(), eventId);
        return ApiResponse.ok(null, "삭제했습니다.");
    }

    @MenuAccess(value = "ST-08", action = Action.UPDATE)
    @PutMapping("/schedule-items/{itemId}/move")
    public ApiResponse<StudentCalendarService.CalendarItem> move(@AuthenticationPrincipal AuthUser user,
            @PathVariable long itemId, @Valid @RequestBody MoveRequest req) {
        return ApiResponse.ok(calendar.move(user.userId(), itemId, req.movedDate()));
    }

    @MenuAccess(value = "ST-08", action = Action.UPDATE)
    @DeleteMapping("/schedule-items/{itemId}/move")
    public ApiResponse<StudentCalendarService.CalendarItem> revert(@AuthenticationPrincipal AuthUser user,
            @PathVariable long itemId) {
        return ApiResponse.ok(calendar.revert(user.userId(), itemId));
    }
}
