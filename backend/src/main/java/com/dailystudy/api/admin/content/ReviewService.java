package com.dailystudy.api.admin.content;

import com.dailystudy.api.admin.content.ContentMapper.PackageRow;
import com.dailystudy.api.admin.content.ContentMapper.ReviewRow;
import com.dailystudy.api.common.audit.AuditLogService;
import com.dailystudy.api.common.cache.LearningCache;
import com.dailystudy.api.common.error.BusinessException;
import com.dailystudy.api.common.error.ErrorCode;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 검수 상태 전이(10_기획 6장):
 * DRAFT/REJECTED --submit(필수 구성 COMPLETE)--> REVIEW_PENDING --approve--> APPROVED(현재 제공 버전)
 * REVIEW_PENDING --reject(사유)--> REJECTED, APPROVED --suspend--> SUSPENDED --resume--> APPROVED.
 * 규칙을 벗어난 요청은 409 INVALID_STATE.
 */
@Service
public class ReviewService {

    public enum Action { SUBMIT, APPROVE, REJECT, SUSPEND, RESUME }

    private static final Map<Action, Set<String>> ALLOWED_FROM = Map.of(
            Action.SUBMIT, Set.of("DRAFT", "REJECTED"),
            Action.APPROVE, Set.of("REVIEW_PENDING"),
            Action.REJECT, Set.of("REVIEW_PENDING"),
            Action.SUSPEND, Set.of("APPROVED"),
            Action.RESUME, Set.of("SUSPENDED"));

    private final ContentMapper mapper;
    private final ContentService contents;
    private final AuditLogService audit;
    private final LearningCache cache;

    public ReviewService(ContentMapper mapper, ContentService contents, AuditLogService audit, LearningCache cache) {
        this.mapper = mapper;
        this.contents = contents;
        this.audit = audit;
        this.cache = cache;
    }

    /** 상태 전이 규칙만 따로 검사한다(단위 테스트 대상). */
    public static void checkTransition(Action action, String fromStatus) {
        if (!ALLOWED_FROM.get(action).contains(fromStatus)) {
            throw new BusinessException(ErrorCode.INVALID_STATE,
                    "현재 상태(" + fromStatus + ")에서는 " + action + " 처리를 할 수 없습니다.");
        }
    }

    @Transactional
    public ContentService.PackageView act(long packageId, Action action, String comment, long actorId) {
        PackageRow p = mapper.lockPackage(packageId);
        if (p == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "콘텐츠를 찾을 수 없습니다.");
        }
        checkTransition(action, p.reviewStatus());
        switch (action) {
            case SUBMIT -> {
                CompletenessChecker.Result result = contents.recompute(packageId);
                if (!result.complete()) {
                    throw new BusinessException(ErrorCode.INVALID_STATE,
                            "필수 구성이 완료되지 않았습니다: " + String.join(", ", result.missingItems()));
                }
                mapper.updateReviewStatus(packageId, "REVIEW_PENDING", actorId);
            }
            case APPROVE -> {
                if (!contents.recompute(packageId).complete()) {
                    throw new BusinessException(ErrorCode.INVALID_STATE, "필수 구성이 완료되지 않아 승인할 수 없습니다.");
                }
                mapper.clearCurrentApproved(p.chapterId(), packageId);
                mapper.approve(packageId, actorId);
                audit.log(actorId, AuditLogService.Actions.CONTENT_APPROVE, "CONTENT_PACKAGE", packageId,
                        Map.of("reviewStatus", p.reviewStatus()), Map.of("reviewStatus", "APPROVED", "version", p.version()));
                cache.bumpGlobal();
            }
            case REJECT -> {
                if (comment == null || comment.isBlank()) {
                    throw new BusinessException(ErrorCode.VALIDATION_FAILED, "반려 사유를 입력하세요.");
                }
                mapper.updateReviewStatus(packageId, "REJECTED", actorId);
                audit.log(actorId, AuditLogService.Actions.CONTENT_REJECT, "CONTENT_PACKAGE", packageId,
                        Map.of("reviewStatus", p.reviewStatus()), Map.of("reviewStatus", "REJECTED", "comment", comment));
            }
            case SUSPEND -> {
                mapper.updateReviewStatus(packageId, "SUSPENDED", actorId);
                audit.log(actorId, AuditLogService.Actions.CONTENT_SUSPEND, "CONTENT_PACKAGE", packageId,
                        Map.of("reviewStatus", p.reviewStatus()), Map.of("reviewStatus", "SUSPENDED"));
                cache.bumpGlobal();
            }
            case RESUME -> {
                mapper.updateReviewStatus(packageId, "APPROVED", actorId);
                audit.log(actorId, AuditLogService.Actions.CONTENT_RESUME, "CONTENT_PACKAGE", packageId,
                        Map.of("reviewStatus", p.reviewStatus()), Map.of("reviewStatus", "APPROVED"));
                cache.bumpGlobal();
            }
        }
        mapper.insertReview(packageId, action.name(), comment == null || comment.isBlank() ? null : comment.trim(), actorId);
        return contents.view(mapper.findPackage(packageId));
    }

    public List<ReviewRow> reviews(long packageId) {
        contents.packageRow(packageId);
        return mapper.findReviews(packageId);
    }
}
