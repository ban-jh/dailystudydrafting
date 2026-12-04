package com.dailystudy.api.user.student;

import com.dailystudy.api.common.cache.LearningCache;
import com.dailystudy.api.common.error.BusinessException;
import com.dailystudy.api.common.error.ErrorCode;
import com.dailystudy.api.common.time.AppClock;
import com.dailystudy.api.common.user.UserMapper;
import com.dailystudy.api.common.user.UserMapper.UserRow;
import com.dailystudy.api.user.student.StudentMapper.CourseRow;
import com.dailystudy.api.user.student.StudentMapper.LinkCodeRow;
import com.dailystudy.api.user.student.StudentMapper.LinkRow;
import com.dailystudy.api.user.student.StudentMapper.OptionRow;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** ST-07 학생 정보: 학교 정보, 수강 과목·교과서, 보호자 연결(코드 발급, 승인·거절·해제). */
@Service
public class StudentAccountService {

    public static final int MAX_GUARDIANS = 2;
    public static final int MAX_CHILDREN = 5;
    /** 헷갈리는 글자(0/O, 1/I/L)를 뺀 연결 코드 문자 */
    private static final String CODE_CHARS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    public record ProfileView(Long userId, String email, String name, LocalDate birthDate, String schoolName,
            String schoolLevel, String grade, String status) {
    }

    public record ProfileUpdateResult(ProfileView profile, boolean gradeChanged, boolean courseResetRequired) {
    }

    public record TextbookOption(Long textbookId, String publisher, String name) {
    }

    public record CourseOption(Long subjectId, String subjectName, boolean textbookRequired, List<TextbookOption> textbooks) {
    }

    public record CourseView(Long subjectId, String subjectName, Long textbookId, String textbookName, String publisher) {
    }

    public record CourseInput(Long subjectId, Long textbookId) {
    }

    public record LinkCodeView(String code, LocalDateTime expiresAt) {
    }

    public record GuardianView(Long linkId, Long parentId, String parentName, String parentEmail, String status,
            LocalDateTime consentGivenAt, LocalDateTime linkedAt, LocalDateTime requestedAt) {
    }

    private final StudentMapper mapper;
    private final UserMapper users;
    private final AppClock clock;
    private final LearningCache cache;

    public StudentAccountService(StudentMapper mapper, UserMapper users, AppClock clock, LearningCache cache) {
        this.mapper = mapper;
        this.users = users;
        this.clock = clock;
        this.cache = cache;
    }

    // ---------------------------------------------------------------- 학교 정보

    public ProfileView profile(long studentId) {
        UserRow u = users.findById(studentId);
        UserMapper.StudentProfileRow p = users.findStudentProfile(studentId);
        return new ProfileView(u.userId(), u.email(), u.name(), p.birthDate(), p.schoolName(), p.schoolLevel(), p.grade(),
                u.status());
    }

    /** 학년을 바꾸면 수강 과목과 다른 학년 스케줄 항목의 개인 조정을 지우고 재등록을 안내한다(풀이 기록은 유지). */
    @Transactional
    public ProfileUpdateResult updateProfile(long studentId, String name, String schoolName, String schoolLevel, String grade) {
        if (!grade.matches("(MIDDLE|HIGH)_[1-3]") || !grade.startsWith(schoolLevel + "_")) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "학교급과 학년이 맞지 않습니다.");
        }
        UserRow u = users.findById(studentId);
        UserMapper.StudentProfileRow before = users.findStudentProfile(studentId);
        users.updateNameAndPhone(studentId, name.trim(), u.phone());
        users.updateStudentProfile(new UserMapper.StudentProfileRow(studentId, before.birthDate(), schoolName.trim(),
                schoolLevel, grade));
        boolean gradeChanged = !before.grade().equals(grade);
        if (gradeChanged) {
            mapper.deleteCourses(studentId);
            mapper.deleteOverridesOutsideGrade(studentId, grade);
        }
        cache.bumpStudent(studentId);
        return new ProfileUpdateResult(profile(studentId), gradeChanged, gradeChanged);
    }

    // ---------------------------------------------------------------- 수강 과목·교과서

    public List<CourseOption> courseOptions(long studentId) {
        String grade = users.findStudentProfile(studentId).grade();
        Map<Long, CourseOption> options = new LinkedHashMap<>();
        for (OptionRow r : mapper.findCourseOptions(grade)) {
            CourseOption o = options.computeIfAbsent(r.subjectId(),
                    k -> new CourseOption(r.subjectId(), r.subjectName(), false, new ArrayList<>()));
            if (r.textbookId() != null) {
                o.textbooks().add(new TextbookOption(r.textbookId(), r.publisher(), r.textbookName()));
            }
        }
        return options.values().stream()
                .map(o -> new CourseOption(o.subjectId(), o.subjectName(), !o.textbooks().isEmpty(), o.textbooks()))
                .toList();
    }

    public List<CourseView> courses(long studentId) {
        return mapper.findCourses(studentId).stream().map(StudentAccountService::courseView).toList();
    }

    private static CourseView courseView(CourseRow c) {
        return new CourseView(c.subjectId(), c.subjectName(), c.textbookId(), c.textbookName(), c.publisher());
    }

    /**
     * 수강 과목 전체를 바꾼다(11_화면컨텐츠 7.5). 학생 학년의 사용 중 과목만, 과목마다 교과서 하나.
     * 교과서가 없는(공통뿐인) 과목은 교과서 없이 등록한다.
     */
    @Transactional
    public List<CourseView> saveCourses(long studentId, List<CourseInput> inputs) {
        Map<Long, CourseOption> options = new LinkedHashMap<>();
        courseOptions(studentId).forEach(o -> options.put(o.subjectId(), o));
        Set<Long> seen = new HashSet<>();
        for (CourseInput in : inputs) {
            CourseOption option = in.subjectId() == null ? null : options.get(in.subjectId());
            if (option == null) {
                throw new BusinessException(ErrorCode.VALIDATION_FAILED, "학생 학년의 과목만 등록할 수 있습니다.");
            }
            if (!seen.add(in.subjectId())) {
                throw new BusinessException(ErrorCode.VALIDATION_FAILED, "같은 과목을 두 번 등록할 수 없습니다.");
            }
            if (option.textbookRequired()) {
                boolean valid = in.textbookId() != null
                        && option.textbooks().stream().anyMatch(t -> t.textbookId().equals(in.textbookId()));
                if (!valid) {
                    throw new BusinessException(ErrorCode.VALIDATION_FAILED, option.subjectName() + "의 교과서를 고르세요.");
                }
            } else if (in.textbookId() != null) {
                throw new BusinessException(ErrorCode.VALIDATION_FAILED, option.subjectName() + "은 교과서를 고르지 않습니다.");
            }
        }
        mapper.deleteCourses(studentId);
        for (CourseInput in : inputs) {
            mapper.insertCourse(studentId, in.subjectId(), in.textbookId());
        }
        cache.bumpStudent(studentId);
        return courses(studentId);
    }

    // ---------------------------------------------------------------- 보호자 연결

    static String newCode() {
        StringBuilder sb = new StringBuilder(8);
        for (int i = 0; i < 8; i++) {
            sb.append(CODE_CHARS.charAt(RANDOM.nextInt(CODE_CHARS.length())));
        }
        return sb.toString();
    }

    /** 8자리, 24시간 유효. 다시 발급하면 이전 코드는 무효(동의 대기 학생도 발급 가능). */
    @Transactional
    public LinkCodeView issueLinkCode(long studentId) {
        LocalDateTime expires = clock.now().plusHours(24);
        for (int attempt = 0; attempt < 5; attempt++) {
            String code = newCode();
            try {
                mapper.upsertLinkCode(studentId, code, expires);
                LinkCodeRow row = mapper.findLinkCode(studentId);
                return new LinkCodeView(row.code(), row.expiresAt());
            } catch (DuplicateKeyException e) {
                // 다른 학생 코드와 겹치면 새로 만든다
            }
        }
        throw new BusinessException(ErrorCode.INTERNAL_ERROR);
    }

    public List<GuardianView> guardians(long studentId) {
        return mapper.findLinksOfStudent(studentId).stream()
                .map(l -> new GuardianView(l.linkId(), l.parentId(), l.parentName(), maskEmail(l.parentEmail()), l.status(),
                        l.consentGivenAt(), l.linkedAt(), l.createdAt()))
                .toList();
    }

    static String maskEmail(String email) {
        int at = email.indexOf('@');
        if (at <= 2) {
            return email.charAt(0) + "***" + email.substring(at);
        }
        return email.substring(0, 2) + "***" + email.substring(at);
    }

    private LinkRow ownLink(long studentId, long linkId) {
        LinkRow link = mapper.lockLink(linkId);
        if (link == null || link.studentId() != studentId) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "연결 요청을 찾을 수 없습니다.");
        }
        return link;
    }

    @Transactional
    public List<GuardianView> approve(long studentId, long linkId) {
        LinkRow link = ownLink(studentId, linkId);
        if (!"PENDING".equals(link.status())) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "승인 대기 중인 요청만 승인할 수 있습니다.");
        }
        if (mapper.countLinkedGuardians(studentId) >= MAX_GUARDIANS) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "보호자는 최대 " + MAX_GUARDIANS + "명까지 연결할 수 있습니다.");
        }
        if (mapper.countLinkedChildren(link.parentId()) >= MAX_CHILDREN) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "이 보호자는 자녀를 더 연결할 수 없습니다(최대 " + MAX_CHILDREN + "명).");
        }
        mapper.updateLinkStatus(linkId, "LINKED", studentId);
        return guardians(studentId);
    }

    @Transactional
    public List<GuardianView> reject(long studentId, long linkId) {
        LinkRow link = ownLink(studentId, linkId);
        if (!"PENDING".equals(link.status())) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "승인 대기 중인 요청만 거절할 수 있습니다.");
        }
        mapper.updateLinkStatus(linkId, "REJECTED", studentId);
        return guardians(studentId);
    }

    @Transactional
    public List<GuardianView> unlink(long studentId, long linkId) {
        LinkRow link = ownLink(studentId, linkId);
        if (!"LINKED".equals(link.status()) && !"PENDING".equals(link.status())) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "연결된 보호자만 해제할 수 있습니다.");
        }
        mapper.updateLinkStatus(linkId, "UNLINKED", studentId);
        return guardians(studentId);
    }
}
