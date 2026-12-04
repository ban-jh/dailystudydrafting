package com.dailystudy.api.user.parent;

import com.dailystudy.api.common.error.BusinessException;
import com.dailystudy.api.common.error.ErrorCode;
import com.dailystudy.api.common.response.PageQuery;
import com.dailystudy.api.common.response.PageResponse;
import com.dailystudy.api.common.security.AuthUser;
import com.dailystudy.api.common.time.AppClock;
import com.dailystudy.api.common.user.UserMapper;
import com.dailystudy.api.common.user.UserMapper.UserRow;
import com.dailystudy.api.user.student.StudentAccountService;
import com.dailystudy.api.user.student.StudentMapper;
import com.dailystudy.api.user.student.StudentMapper.LinkCodeRow;
import com.dailystudy.api.user.student.StudentMapper.LinkRow;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 학부모 기능(PA-01, PA-03). 권한 3단계: 연결(LINKED)된 자녀만 조회하고, 아니면 존재를 숨기려 404.
 * 자녀 결과는 날짜·과목·챕터·유형·맞힌 수·점수만 내보낸다(답안·문항별 정오 없음, DTO 분리).
 */
@Service
public class ParentService {

    public record ChildView(Long linkId, Long studentId, String name, String schoolName, String grade, String status,
            LocalDateTime linkedAt) {
    }

    /** 학부모용 풀이 목록 항목. 학생 답안·문항별 정오 필드를 두지 않는다. */
    public record ChildAttemptView(Long attemptId, LocalDate submittedDate, String subjectName, String chapterTitle,
            String questionSet, Integer correctCount, Integer totalCount, Integer score) {
    }

    public record LinkView(Long linkId, Long studentId, String studentName, String status, LocalDateTime consentGivenAt,
            LocalDateTime linkedAt, LocalDateTime requestedAt, boolean consentRequired) {
    }

    public record ProfileView(Long userId, String email, String name, String phone) {
    }

    private final StudentMapper studentMapper;
    private final UserMapper users;
    private final AppClock clock;

    public ParentService(StudentMapper studentMapper, UserMapper users, AppClock clock) {
        this.studentMapper = studentMapper;
        this.users = users;
        this.clock = clock;
    }

    public List<ChildView> children(long parentId) {
        return studentMapper.findLinksOfParent(parentId).stream().filter(l -> "LINKED".equals(l.status()))
                .map(l -> {
                    UserRow student = users.findById(l.studentId());
                    UserMapper.StudentProfileRow p = users.findStudentProfile(l.studentId());
                    return new ChildView(l.linkId(), l.studentId(), student.name(), p == null ? null : p.schoolName(),
                            p == null ? null : p.grade(), student.status(), l.linkedAt());
                }).toList();
    }

    /** 연결되지 않은 학생이면 404(존재 여부를 숨긴다). */
    void requireLinkedChild(long parentId, long studentId) {
        if (!studentMapper.isLinked(studentId, parentId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "연결된 자녀가 아닙니다.");
        }
    }

    public PageResponse<ChildAttemptView> childAttempts(long parentId, long studentId, LocalDate from, LocalDate to,
            Long subjectId, PageQuery q) {
        requireLinkedChild(parentId, studentId);
        List<ChildAttemptView> items = studentMapper.findAttempts(studentId, from, to, subjectId, q.limit(), q.offset())
                .stream()
                .map(a -> new ChildAttemptView(a.attemptId(), a.submittedAt().toLocalDate(), a.subjectName(),
                        a.chapterTitle(), a.questionSet(), a.correctCount(), a.totalCount(), a.score()))
                .toList();
        return PageResponse.of(items, studentMapper.countAttempts(studentId, from, to, subjectId), q);
    }

    public List<LinkView> links(long parentId) {
        return studentMapper.findLinksOfParent(parentId).stream().map(this::linkView).toList();
    }

    private LinkView linkView(LinkRow l) {
        UserRow student = users.findById(l.studentId());
        boolean consentRequired = "LINKED".equals(l.status()) && AuthUser.CONSENT_PENDING.equals(student.status());
        return new LinkView(l.linkId(), l.studentId(), l.studentName(), l.status(), l.consentGivenAt(), l.linkedAt(),
                l.createdAt(), consentRequired);
    }

    /** 자녀가 발급한 연결 코드를 입력하면 승인 대기(PENDING) 연결이 생긴다(11_화면컨텐츠 7.4). */
    @Transactional
    public LinkView requestLink(long parentId, String rawCode) {
        String code = rawCode == null ? "" : rawCode.trim().toUpperCase(Locale.ROOT);
        LinkCodeRow row = studentMapper.findLinkCodeByCode(code);
        if (row == null || row.expiresAt().isBefore(clock.now())) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "연결 코드가 올바르지 않거나 만료되었습니다.");
        }
        UserRow student = users.findById(row.studentId());
        if (student == null || !"STUDENT".equals(student.role()) || AuthUser.WITHDRAWN.equals(student.status())) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "연결 코드가 올바르지 않거나 만료되었습니다.");
        }
        LinkRow existing = studentMapper.findLink(row.studentId(), parentId);
        if (existing != null && ("PENDING".equals(existing.status()) || "LINKED".equals(existing.status()))) {
            throw new BusinessException(ErrorCode.DUPLICATED, "이미 연결되었거나 승인을 기다리는 자녀입니다.");
        }
        if (studentMapper.countLinkedChildren(parentId) >= StudentAccountService.MAX_CHILDREN) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "자녀는 최대 " + StudentAccountService.MAX_CHILDREN + "명까지 연결할 수 있습니다.");
        }
        if (studentMapper.countLinkedGuardians(row.studentId()) >= StudentAccountService.MAX_GUARDIANS) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "이 학생은 보호자를 더 연결할 수 없습니다.");
        }
        studentMapper.upsertPendingLink(row.studentId(), parentId);
        return linkView(studentMapper.findLink(row.studentId(), parentId));
    }

    private LinkRow ownLink(long parentId, long linkId) {
        LinkRow link = studentMapper.lockLink(linkId);
        if (link == null || link.parentId() != parentId) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "연결을 찾을 수 없습니다.");
        }
        return link;
    }

    @Transactional
    public List<LinkView> unlink(long parentId, long linkId) {
        LinkRow link = ownLink(parentId, linkId);
        if (!"LINKED".equals(link.status()) && !"PENDING".equals(link.status())) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "연결되었거나 승인 대기 중인 자녀만 해제할 수 있습니다.");
        }
        studentMapper.updateLinkStatus(linkId, "UNLINKED", parentId);
        return links(parentId);
    }

    /** 14세 미만 자녀 가입 동의: 연결된 보호자만, 자녀 계정을 동의 대기 → 활성으로 바꾼다. */
    @Transactional
    public LinkView consent(long parentId, long linkId) {
        LinkRow link = ownLink(parentId, linkId);
        if (!"LINKED".equals(link.status())) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "자녀가 연결을 승인한 뒤에 동의할 수 있습니다.");
        }
        UserRow student = users.findById(link.studentId());
        if (!AuthUser.CONSENT_PENDING.equals(student.status())) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "동의가 필요한 자녀가 아닙니다.");
        }
        studentMapper.markConsent(linkId, parentId);
        users.updateStatus(link.studentId(), AuthUser.ACTIVE, parentId);
        return linkView(studentMapper.lockLink(linkId));
    }

    public ProfileView profile(long parentId) {
        UserRow u = users.findById(parentId);
        return new ProfileView(u.userId(), u.email(), u.name(), u.phone());
    }

    @Transactional
    public ProfileView updateProfile(long parentId, String name, String phone) {
        users.updateNameAndPhone(parentId, name.trim(), phone.trim());
        return profile(parentId);
    }
}
