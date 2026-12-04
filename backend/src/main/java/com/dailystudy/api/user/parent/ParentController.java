package com.dailystudy.api.user.parent;

import com.dailystudy.api.common.permission.MenuAccess;
import com.dailystudy.api.common.permission.MenuAccess.Action;
import com.dailystudy.api.common.response.ApiResponse;
import com.dailystudy.api.common.response.PageQuery;
import com.dailystudy.api.common.response.PageResponse;
import com.dailystudy.api.common.security.AuthUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 학부모 API (14_API목록 3장, PA-01·PA-03). */
@RestController
@RequestMapping("/api/user/parent")
public class ParentController {

    public record LinkRequest(@NotBlank @Size(min = 8, max = 8, message = "연결 코드 8자리를 입력하세요.") String code) {
    }

    public record ProfileRequest(@NotBlank @Size(max = 50) String name,
            @NotBlank @Pattern(regexp = "^01[016789]-?\\d{3,4}-?\\d{4}$", message = "휴대전화 번호 형식이 아닙니다.") String phone) {
    }

    private final ParentService parents;

    public ParentController(ParentService parents) {
        this.parents = parents;
    }

    @MenuAccess("PA-01")
    @GetMapping("/children")
    public ApiResponse<List<ParentService.ChildView>> children(@AuthenticationPrincipal AuthUser user) {
        return ApiResponse.ok(parents.children(user.userId()));
    }

    @MenuAccess("PA-01")
    @GetMapping("/children/{studentId}/attempts")
    public ApiResponse<PageResponse<ParentService.ChildAttemptView>> childAttempts(@AuthenticationPrincipal AuthUser user,
            @PathVariable long studentId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long subjectId, @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return ApiResponse.ok(parents.childAttempts(user.userId(), studentId, from, to, subjectId, PageQuery.of(page, size)));
    }

    /** 연결·요청 중인 자녀 목록(연결 상태 화면). */
    @MenuAccess("PA-03")
    @GetMapping("/links")
    public ApiResponse<List<ParentService.LinkView>> links(@AuthenticationPrincipal AuthUser user) {
        return ApiResponse.ok(parents.links(user.userId()));
    }

    @MenuAccess(value = "PA-03", action = Action.CREATE)
    @PostMapping("/links")
    public ApiResponse<ParentService.LinkView> requestLink(@AuthenticationPrincipal AuthUser user,
            @Valid @RequestBody LinkRequest req) {
        return ApiResponse.ok(parents.requestLink(user.userId(), req.code()));
    }

    @MenuAccess(value = "PA-03", action = Action.DELETE)
    @DeleteMapping("/links/{linkId}")
    public ApiResponse<List<ParentService.LinkView>> unlink(@AuthenticationPrincipal AuthUser user, @PathVariable long linkId) {
        return ApiResponse.ok(parents.unlink(user.userId(), linkId));
    }

    @MenuAccess(value = "PA-03", action = Action.UPDATE)
    @PostMapping("/links/{linkId}/consent")
    public ApiResponse<ParentService.LinkView> consent(@AuthenticationPrincipal AuthUser user, @PathVariable long linkId) {
        return ApiResponse.ok(parents.consent(user.userId(), linkId));
    }

    @MenuAccess("PA-03")
    @GetMapping("/profile")
    public ApiResponse<ParentService.ProfileView> profile(@AuthenticationPrincipal AuthUser user) {
        return ApiResponse.ok(parents.profile(user.userId()));
    }

    @MenuAccess(value = "PA-03", action = Action.UPDATE)
    @PutMapping("/profile")
    public ApiResponse<ParentService.ProfileView> updateProfile(@AuthenticationPrincipal AuthUser user,
            @Valid @RequestBody ProfileRequest req) {
        return ApiResponse.ok(parents.updateProfile(user.userId(), req.name(), req.phone()));
    }
}
