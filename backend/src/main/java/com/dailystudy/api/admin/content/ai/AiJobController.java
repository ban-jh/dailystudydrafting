package com.dailystudy.api.admin.content.ai;

import com.dailystudy.api.common.permission.MenuAccess;
import com.dailystudy.api.common.permission.MenuAccess.Action;
import com.dailystudy.api.common.response.ApiResponse;
import com.dailystudy.api.common.response.PageQuery;
import com.dailystudy.api.common.response.PageResponse;
import com.dailystudy.api.common.security.AuthUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** AI 콘텐츠 생성 API (14_API목록 4장, AD-03 AI 생성 탭·AD-01 생성 상태). 화면은 작업 상태를 폴링한다. */
@RestController
@RequestMapping("/api/admin")
public class AiJobController {

    /** 비운 수량은 서비스 설정의 필수 구성 기준값을 쓴다. */
    public record AiJobRequest(@Min(0) @Max(5) Integer materialCount, @Min(0) @Max(10) Integer checkCount,
            @Min(0) @Max(20) Integer basicCount, @Min(0) @Max(10) Integer advancedCount,
            @Size(max = 1000) String scopeMemo) {
    }

    private final AiJobService jobs;

    public AiJobController(AiJobService jobs) {
        this.jobs = jobs;
    }

    private static int n(Integer v) {
        return v == null ? 0 : v;
    }

    @MenuAccess(value = "AD-03", action = Action.CREATE)
    @PostMapping("/chapters/{chapterId}/ai-jobs")
    public ApiResponse<AiJobService.JobRow> request(@AuthenticationPrincipal AuthUser user, @PathVariable long chapterId,
            @Valid @RequestBody(required = false) AiJobRequest req) {
        AiJobService.JobParams params = req == null ? null : new AiJobService.JobParams(n(req.materialCount()),
                n(req.checkCount()), n(req.basicCount()), n(req.advancedCount()), req.scopeMemo());
        return ApiResponse.ok(jobs.request(chapterId, params, user.userId()), "생성을 요청했습니다.");
    }

    @MenuAccess("AD-01")
    @GetMapping("/ai-jobs")
    public ApiResponse<PageResponse<AiJobService.JobRow>> list(@RequestParam(required = false) String status,
            @RequestParam(required = false) Long chapterId, @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return ApiResponse.ok(jobs.search(status, chapterId, PageQuery.of(page, size)));
    }

    @MenuAccess("AD-03")
    @GetMapping("/ai-jobs/{jobId}")
    public ApiResponse<AiJobService.JobRow> detail(@PathVariable long jobId) {
        return ApiResponse.ok(jobs.job(jobId));
    }

    @MenuAccess(value = "AD-03", action = Action.CREATE)
    @PostMapping("/ai-jobs/{jobId}/retry")
    public ApiResponse<AiJobService.JobRow> retry(@AuthenticationPrincipal AuthUser user, @PathVariable long jobId) {
        return ApiResponse.ok(jobs.retry(jobId, user.userId()), "다시 요청했습니다.");
    }
}
