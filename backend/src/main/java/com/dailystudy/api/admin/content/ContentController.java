package com.dailystudy.api.admin.content;

import com.dailystudy.api.admin.content.ContentMapper.ChapterRow;
import com.dailystudy.api.admin.content.ContentMapper.ContentStatusRow;
import com.dailystudy.api.admin.content.ContentMapper.PackageSummaryRow;
import com.dailystudy.api.admin.content.ContentMapper.ReviewRow;
import com.dailystudy.api.admin.content.ContentMapper.SubjectRow;
import com.dailystudy.api.admin.content.ContentMapper.TextbookRow;
import com.dailystudy.api.common.error.BusinessException;
import com.dailystudy.api.common.error.ErrorCode;
import com.dailystudy.api.common.permission.MenuAccess;
import com.dailystudy.api.common.permission.MenuAccess.Action;
import com.dailystudy.api.common.response.ApiResponse;
import com.dailystudy.api.common.response.PageQuery;
import com.dailystudy.api.common.response.PageResponse;
import com.dailystudy.api.common.security.AuthUser;
import com.dailystudy.api.common.storage.FileStorage;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** 관리자 콘텐츠 API (14_API목록 4장): AD-01 학습 정보 목록, AD-02 과목·교과서·챕터, AD-03 콘텐츠 편집·검수. */
@RestController
@RequestMapping("/api/admin")
public class ContentController {

    public record SubjectRequest(@NotBlank @Size(max = 50) String name,
            @NotBlank @Pattern(regexp = "MIDDLE|HIGH") String schoolLevel, @NotBlank String grade, Integer sortOrder) {
    }

    public record SubjectUpdateRequest(@Size(max = 50) String name, @Pattern(regexp = "MIDDLE|HIGH") String schoolLevel,
            String grade, Integer sortOrder, @Pattern(regexp = "Y|N") String useYn) {
    }

    public record TextbookRequest(@NotBlank @Size(max = 50) String publisher, @NotBlank @Size(max = 100) String name,
            Integer sortOrder) {
    }

    public record TextbookUpdateRequest(@Size(max = 50) String publisher, @Size(max = 100) String name,
            Integer sortOrder, @Pattern(regexp = "Y|N") String useYn) {
    }

    public record ChapterRequest(Long textbookId, @NotBlank @Size(max = 200) String title,
            @Size(max = 1000) String description, @Size(max = 20) String curriculumVersion,
            @Size(max = 50) String achievementCode) {
    }

    public record ChapterUpdateRequest(@Size(max = 200) String title, @Size(max = 1000) String description,
            @Pattern(regexp = "Y|N") String useYn, @Size(max = 20) String curriculumVersion,
            @Size(max = 50) String achievementCode) {
    }

    public record ChapterOrderRequest(@NotEmpty List<Long> chapterIds) {
    }

    public record PackageCreateRequest(Long copyFromPackageId) {
    }

    public record MaterialRequest(@NotBlank @Size(max = 200) String title, @NotBlank String bodyMd,
            @NotBlank @Size(max = 500) String source, Integer sortOrder) {
    }

    public record ChoiceRequest(@Size(max = 5) String label, @NotBlank String bodyMd, boolean isCorrect) {
    }

    public record QuestionRequest(@NotBlank String questionSet, @NotBlank String questionType, @NotBlank String bodyMd,
            @Size(max = 200) String answerText, @NotBlank String explanationMd, @Min(1) @Max(5) Integer difficulty,
            @NotBlank @Size(max = 500) String source, Integer sortOrder, @Valid List<ChoiceRequest> choices) {

        ContentService.QuestionInput toInput() {
            return new ContentService.QuestionInput(questionSet, questionType, bodyMd, answerText, explanationMd,
                    difficulty, source, sortOrder, choices == null ? List.of()
                            : choices.stream().map(c -> new ContentService.ChoiceInput(c.label(), c.bodyMd(), c.isCorrect())).toList());
        }
    }

    public record ReviewRequest(@Size(max = 1000) String comment) {
    }

    private static final Map<String, String> IMAGE_TYPES = Map.of(
            "image/png", "png", "image/jpeg", "jpg", "image/gif", "gif", "image/webp", "webp");

    private final CurriculumService curriculum;
    private final ContentService contents;
    private final ReviewService reviews;
    private final ContentMapper mapper;
    private final FileStorage storage;

    public ContentController(CurriculumService curriculum, ContentService contents, ReviewService reviews,
            ContentMapper mapper, FileStorage storage) {
        this.curriculum = curriculum;
        this.contents = contents;
        this.reviews = reviews;
        this.mapper = mapper;
        this.storage = storage;
    }

    // ---------------------------------------------------------------- AD-01

    @MenuAccess(value = "AD-01")
    @GetMapping("/contents")
    public ApiResponse<PageResponse<ContentStatusRow>> contents(@RequestParam(required = false) String schoolLevel,
            @RequestParam(required = false) String grade, @RequestParam(required = false) Long subjectId,
            @RequestParam(required = false) Long textbookId, @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword, @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        PageQuery q = PageQuery.of(page, size);
        List<ContentStatusRow> rows = mapper.findContentStatus(schoolLevel, grade, subjectId, textbookId, keyword, status,
                q.limit(), q.offset());
        long total = mapper.countContentStatus(schoolLevel, grade, subjectId, textbookId, keyword, status);
        return ApiResponse.ok(PageResponse.of(rows, total, q));
    }

    // ---------------------------------------------------------------- AD-02 과목

    @MenuAccess(value = "AD-02")
    @GetMapping("/subjects")
    public ApiResponse<List<SubjectRow>> subjects(@RequestParam(required = false) String schoolLevel,
            @RequestParam(required = false) String grade, @RequestParam(defaultValue = "false") boolean includeInactive) {
        return ApiResponse.ok(curriculum.subjects(schoolLevel, grade, includeInactive));
    }

    @MenuAccess(value = "AD-02")
    @GetMapping("/subjects/{id}")
    public ApiResponse<SubjectRow> subject(@PathVariable long id) {
        return ApiResponse.ok(curriculum.subject(id));
    }

    @MenuAccess(value = "AD-02", action = Action.CREATE)
    @PostMapping("/subjects")
    public ApiResponse<SubjectRow> createSubject(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody SubjectRequest req) {
        return ApiResponse.ok(curriculum.createSubject(
                new CurriculumService.SubjectInput(req.name(), req.schoolLevel(), req.grade(), req.sortOrder(), null), user.userId()));
    }

    @MenuAccess(value = "AD-02", action = Action.UPDATE)
    @PutMapping("/subjects/{id}")
    public ApiResponse<SubjectRow> updateSubject(@AuthenticationPrincipal AuthUser user, @PathVariable long id,
            @Valid @RequestBody SubjectUpdateRequest req) {
        return ApiResponse.ok(curriculum.updateSubject(id, new CurriculumService.SubjectInput(req.name(), req.schoolLevel(),
                req.grade(), req.sortOrder(), req.useYn()), user.userId()));
    }

    // ---------------------------------------------------------------- AD-02 교과서

    @MenuAccess(value = "AD-02")
    @GetMapping("/subjects/{id}/textbooks")
    public ApiResponse<List<TextbookRow>> textbooks(@PathVariable long id,
            @RequestParam(defaultValue = "false") boolean includeInactive) {
        return ApiResponse.ok(curriculum.textbooks(id, includeInactive));
    }

    @MenuAccess(value = "AD-02", action = Action.CREATE)
    @PostMapping("/subjects/{id}/textbooks")
    public ApiResponse<TextbookRow> createTextbook(@AuthenticationPrincipal AuthUser user, @PathVariable long id,
            @Valid @RequestBody TextbookRequest req) {
        return ApiResponse.ok(curriculum.createTextbook(id,
                new CurriculumService.TextbookInput(req.publisher(), req.name(), req.sortOrder(), null), user.userId()));
    }

    @MenuAccess(value = "AD-02", action = Action.UPDATE)
    @PutMapping("/textbooks/{id}")
    public ApiResponse<TextbookRow> updateTextbook(@AuthenticationPrincipal AuthUser user, @PathVariable long id,
            @Valid @RequestBody TextbookUpdateRequest req) {
        return ApiResponse.ok(curriculum.updateTextbook(id,
                new CurriculumService.TextbookInput(req.publisher(), req.name(), req.sortOrder(), req.useYn()), user.userId()));
    }

    // ---------------------------------------------------------------- AD-02 챕터

    @MenuAccess(value = "AD-02")
    @GetMapping("/subjects/{id}/chapters")
    public ApiResponse<List<ChapterRow>> chapters(@PathVariable long id, @RequestParam(required = false) Long textbookId,
            @RequestParam(defaultValue = "false") boolean common, @RequestParam(defaultValue = "false") boolean includeInactive) {
        return ApiResponse.ok(curriculum.chapters(id, textbookId, common, includeInactive));
    }

    @MenuAccess(value = "AD-02")
    @GetMapping("/chapters/{id}")
    public ApiResponse<ChapterRow> chapter(@PathVariable long id) {
        return ApiResponse.ok(curriculum.chapter(id));
    }

    @MenuAccess(value = "AD-02", action = Action.CREATE)
    @PostMapping("/subjects/{id}/chapters")
    public ApiResponse<ChapterRow> createChapter(@AuthenticationPrincipal AuthUser user, @PathVariable long id,
            @Valid @RequestBody ChapterRequest req) {
        return ApiResponse.ok(curriculum.createChapter(id, new CurriculumService.ChapterInput(req.textbookId(), req.title(),
                req.description(), null, req.curriculumVersion(), req.achievementCode()), user.userId()));
    }

    @MenuAccess(value = "AD-02", action = Action.UPDATE)
    @PutMapping("/chapters/{id}")
    public ApiResponse<ChapterRow> updateChapter(@AuthenticationPrincipal AuthUser user, @PathVariable long id,
            @Valid @RequestBody ChapterUpdateRequest req) {
        return ApiResponse.ok(curriculum.updateChapter(id, new CurriculumService.ChapterInput(null, req.title(),
                req.description(), req.useYn(), req.curriculumVersion(), req.achievementCode()), user.userId()));
    }

    /** textbookId 를 빼면 공통 챕터의 순서를 바꾼다. */
    @MenuAccess(value = "AD-02", action = Action.UPDATE)
    @PutMapping("/subjects/{id}/chapters/order")
    public ApiResponse<List<ChapterRow>> reorderChapters(@AuthenticationPrincipal AuthUser user, @PathVariable long id,
            @RequestParam(required = false) Long textbookId, @Valid @RequestBody ChapterOrderRequest req) {
        return ApiResponse.ok(curriculum.reorder(id, textbookId, req.chapterIds(), user.userId()));
    }

    // ---------------------------------------------------------------- AD-03 버전

    @MenuAccess(value = "AD-03")
    @GetMapping("/chapters/{id}/packages")
    public ApiResponse<List<PackageSummaryRow>> packages(@PathVariable long id) {
        return ApiResponse.ok(contents.packages(id));
    }

    @MenuAccess(value = "AD-03", action = Action.CREATE)
    @PostMapping("/chapters/{id}/packages")
    public ApiResponse<ContentService.PackageDetail> createPackage(@AuthenticationPrincipal AuthUser user,
            @PathVariable long id, @RequestBody(required = false) PackageCreateRequest req) {
        return ApiResponse.ok(contents.createPackage(id, req == null ? null : req.copyFromPackageId(), "MANUAL", user.userId()));
    }

    @MenuAccess(value = "AD-03")
    @GetMapping("/packages/{packageId}")
    public ApiResponse<ContentService.PackageDetail> packageDetail(@PathVariable long packageId) {
        return ApiResponse.ok(contents.detail(packageId));
    }

    @MenuAccess(value = "AD-03")
    @GetMapping("/packages/{packageId}/preview")
    public ApiResponse<ContentService.PreviewView> preview(@PathVariable long packageId) {
        return ApiResponse.ok(contents.preview(packageId));
    }

    // ---------------------------------------------------------------- AD-03 학습자료

    @MenuAccess(value = "AD-03", action = Action.CREATE)
    @PostMapping("/packages/{packageId}/materials")
    public ApiResponse<ContentService.MaterialView> addMaterial(@AuthenticationPrincipal AuthUser user,
            @PathVariable long packageId, @Valid @RequestBody MaterialRequest req) {
        return ApiResponse.ok(contents.addMaterial(packageId,
                new ContentService.MaterialInput(req.title(), req.bodyMd(), req.source(), req.sortOrder()), user.userId()));
    }

    @MenuAccess(value = "AD-03", action = Action.UPDATE)
    @PutMapping("/packages/{packageId}/materials/{materialId}")
    public ApiResponse<ContentService.MaterialView> updateMaterial(@AuthenticationPrincipal AuthUser user,
            @PathVariable long packageId, @PathVariable long materialId, @Valid @RequestBody MaterialRequest req) {
        return ApiResponse.ok(contents.updateMaterial(packageId, materialId,
                new ContentService.MaterialInput(req.title(), req.bodyMd(), req.source(), req.sortOrder()), user.userId()));
    }

    @MenuAccess(value = "AD-03", action = Action.DELETE)
    @DeleteMapping("/packages/{packageId}/materials/{materialId}")
    public ApiResponse<Void> deleteMaterial(@AuthenticationPrincipal AuthUser user, @PathVariable long packageId,
            @PathVariable long materialId) {
        contents.deleteMaterial(packageId, materialId, user.userId());
        return ApiResponse.ok(null, "삭제했습니다.");
    }

    // ---------------------------------------------------------------- AD-03 문항

    @MenuAccess(value = "AD-03", action = Action.CREATE)
    @PostMapping("/packages/{packageId}/questions")
    public ApiResponse<ContentService.QuestionView> addQuestion(@AuthenticationPrincipal AuthUser user,
            @PathVariable long packageId, @Valid @RequestBody QuestionRequest req) {
        return ApiResponse.ok(contents.addQuestion(packageId, req.toInput(), user.userId()));
    }

    @MenuAccess(value = "AD-03", action = Action.UPDATE)
    @PutMapping("/packages/{packageId}/questions/{questionId}")
    public ApiResponse<ContentService.QuestionView> updateQuestion(@AuthenticationPrincipal AuthUser user,
            @PathVariable long packageId, @PathVariable long questionId, @Valid @RequestBody QuestionRequest req) {
        return ApiResponse.ok(contents.updateQuestion(packageId, questionId, req.toInput(), user.userId()));
    }

    @MenuAccess(value = "AD-03", action = Action.DELETE)
    @DeleteMapping("/packages/{packageId}/questions/{questionId}")
    public ApiResponse<Void> deleteQuestion(@AuthenticationPrincipal AuthUser user, @PathVariable long packageId,
            @PathVariable long questionId) {
        contents.deleteQuestion(packageId, questionId, user.userId());
        return ApiResponse.ok(null, "삭제했습니다.");
    }

    // ---------------------------------------------------------------- AD-03 이미지 업로드

    /** multipart: file(5MB 이하 PNG·JPEG·GIF·WEBP), ownerType(MATERIAL|QUESTION), ownerId, altText(선택) */
    @MenuAccess(value = "AD-03", action = Action.CREATE)
    @PostMapping(value = "/files", consumes = "multipart/form-data")
    public ApiResponse<ContentService.AttachmentView> upload(@AuthenticationPrincipal AuthUser user,
            @RequestPart("file") MultipartFile file, @RequestParam @NotBlank String ownerType,
            @RequestParam @NotNull Long ownerId, @RequestParam(required = false) @Size(max = 500) String altText)
            throws IOException {
        if (file.isEmpty()) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "파일을 선택하세요.");
        }
        if (file.getSize() > 5L * 1024 * 1024) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "파일은 5MB 이하만 올릴 수 있습니다.");
        }
        byte[] head;
        try (InputStream in = file.getInputStream()) {
            head = in.readNBytes(12);
        }
        String mime = ImageSniffer.detect(head);
        if (mime == null || !IMAGE_TYPES.containsKey(mime)) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "PNG, JPEG, GIF, WEBP 이미지만 올릴 수 있습니다.");
        }
        contents.checkAttachmentOwner(ownerType, ownerId);
        FileStorage.StoredFile stored;
        try (InputStream in = file.getInputStream()) {
            stored = storage.store(in, IMAGE_TYPES.get(mime));
        }
        return ApiResponse.ok(contents.saveAttachment(ownerType, ownerId, stored, mime, (int) file.getSize(),
                altText, user.userId()));
    }

    // ---------------------------------------------------------------- AD-03 검수

    @MenuAccess(value = "AD-03", action = Action.UPDATE)
    @PostMapping("/packages/{packageId}/submit")
    public ApiResponse<ContentService.PackageView> submit(@AuthenticationPrincipal AuthUser user, @PathVariable long packageId,
            @Valid @RequestBody(required = false) ReviewRequest req) {
        return ApiResponse.ok(reviews.act(packageId, ReviewService.Action.SUBMIT, req == null ? null : req.comment(), user.userId()));
    }

    @MenuAccess(value = "AD-03", action = Action.UPDATE)
    @PostMapping("/packages/{packageId}/approve")
    public ApiResponse<ContentService.PackageView> approve(@AuthenticationPrincipal AuthUser user, @PathVariable long packageId,
            @Valid @RequestBody(required = false) ReviewRequest req) {
        return ApiResponse.ok(reviews.act(packageId, ReviewService.Action.APPROVE, req == null ? null : req.comment(), user.userId()));
    }

    @MenuAccess(value = "AD-03", action = Action.UPDATE)
    @PostMapping("/packages/{packageId}/reject")
    public ApiResponse<ContentService.PackageView> reject(@AuthenticationPrincipal AuthUser user, @PathVariable long packageId,
            @Valid @RequestBody(required = false) ReviewRequest req) {
        return ApiResponse.ok(reviews.act(packageId, ReviewService.Action.REJECT, req == null ? null : req.comment(), user.userId()));
    }

    @MenuAccess(value = "AD-03", action = Action.UPDATE)
    @PostMapping("/packages/{packageId}/suspend")
    public ApiResponse<ContentService.PackageView> suspend(@AuthenticationPrincipal AuthUser user, @PathVariable long packageId,
            @Valid @RequestBody(required = false) ReviewRequest req) {
        return ApiResponse.ok(reviews.act(packageId, ReviewService.Action.SUSPEND, req == null ? null : req.comment(), user.userId()));
    }

    @MenuAccess(value = "AD-03", action = Action.UPDATE)
    @PostMapping("/packages/{packageId}/resume")
    public ApiResponse<ContentService.PackageView> resume(@AuthenticationPrincipal AuthUser user, @PathVariable long packageId,
            @Valid @RequestBody(required = false) ReviewRequest req) {
        return ApiResponse.ok(reviews.act(packageId, ReviewService.Action.RESUME, req == null ? null : req.comment(), user.userId()));
    }

    @MenuAccess(value = "AD-03")
    @GetMapping("/packages/{packageId}/reviews")
    public ApiResponse<List<ReviewRow>> reviewHistory(@PathVariable long packageId) {
        return ApiResponse.ok(reviews.reviews(packageId));
    }
}
