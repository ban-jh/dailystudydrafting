package com.dailystudy.api.admin.content;

import com.dailystudy.api.admin.content.ContentMapper.ChapterRow;
import com.dailystudy.api.admin.content.ContentMapper.SubjectRow;
import com.dailystudy.api.admin.content.ContentMapper.TextbookRow;
import com.dailystudy.api.common.error.BusinessException;
import com.dailystudy.api.common.error.ErrorCode;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** AD-02 과목·교과서·챕터. 삭제 대신 비활성화(USE_YN=N)한다(풀이·스케줄 기록 보존). */
@Service
public class CurriculumService {

    public record SubjectInput(String name, String schoolLevel, String grade, Integer sortOrder, String useYn) {
    }

    public record TextbookInput(String publisher, String name, Integer sortOrder, String useYn) {
    }

    public record ChapterInput(Long textbookId, String title, String description, String useYn,
            String curriculumVersion, String achievementCode) {
    }

    private final ContentMapper mapper;

    public CurriculumService(ContentMapper mapper) {
        this.mapper = mapper;
    }

    public List<SubjectRow> subjects(String schoolLevel, String grade, boolean includeInactive) {
        return mapper.findSubjects(schoolLevel, grade, includeInactive);
    }

    public SubjectRow subject(long id) {
        SubjectRow row = mapper.findSubject(id);
        if (row == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "과목을 찾을 수 없습니다.");
        }
        return row;
    }

    private static void checkGrade(String schoolLevel, String grade) {
        if (grade == null || schoolLevel == null || !grade.startsWith(schoolLevel + "_")) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "학교급과 학년이 맞지 않습니다.");
        }
    }

    @Transactional
    public SubjectRow createSubject(SubjectInput in, long actorId) {
        checkGrade(in.schoolLevel(), in.grade());
        mapper.insertSubject(in.name().trim(), in.schoolLevel(), in.grade(), in.sortOrder() == null ? 0 : in.sortOrder(), actorId);
        return mapper.findSubject(mapper.lastInsertId());
    }

    @Transactional
    public SubjectRow updateSubject(long id, SubjectInput in, long actorId) {
        SubjectRow current = subject(id);
        String level = in.schoolLevel() == null ? current.schoolLevel() : in.schoolLevel();
        String grade = in.grade() == null ? current.grade() : in.grade();
        checkGrade(level, grade);
        mapper.updateSubject(id, in.name() == null ? current.name() : in.name().trim(), level, grade,
                in.sortOrder() == null ? current.sortOrder() : in.sortOrder(),
                in.useYn() == null ? current.useYn() : in.useYn(), actorId);
        return mapper.findSubject(id);
    }

    public List<TextbookRow> textbooks(long subjectId, boolean includeInactive) {
        subject(subjectId);
        return mapper.findTextbooks(subjectId, includeInactive);
    }

    public TextbookRow textbook(long id) {
        TextbookRow row = mapper.findTextbook(id);
        if (row == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "교과서를 찾을 수 없습니다.");
        }
        return row;
    }

    @Transactional
    public TextbookRow createTextbook(long subjectId, TextbookInput in, long actorId) {
        subject(subjectId);
        mapper.insertTextbook(subjectId, in.publisher().trim(), in.name().trim(), in.sortOrder() == null ? 0 : in.sortOrder(), actorId);
        return mapper.findTextbook(mapper.lastInsertId());
    }

    @Transactional
    public TextbookRow updateTextbook(long id, TextbookInput in, long actorId) {
        TextbookRow current = textbook(id);
        mapper.updateTextbook(id, in.publisher() == null ? current.publisher() : in.publisher().trim(),
                in.name() == null ? current.name() : in.name().trim(),
                in.sortOrder() == null ? current.sortOrder() : in.sortOrder(),
                in.useYn() == null ? current.useYn() : in.useYn(), actorId);
        return mapper.findTextbook(id);
    }

    /** textbookId 가 있으면 그 교과서, common=true 면 공통 챕터, 둘 다 없으면 과목 전체. */
    public List<ChapterRow> chapters(long subjectId, Long textbookId, boolean common, boolean includeInactive) {
        subject(subjectId);
        String scope = textbookId != null ? "TEXTBOOK" : common ? "COMMON" : "ALL";
        return mapper.findChapters(subjectId, scope, textbookId, includeInactive);
    }

    public ChapterRow chapter(long id) {
        ChapterRow row = mapper.findChapter(id);
        if (row == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "챕터를 찾을 수 없습니다.");
        }
        return row;
    }

    private void checkTextbookOfSubject(long subjectId, Long textbookId) {
        if (textbookId != null && textbook(textbookId).subjectId() != subjectId) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "교과서가 이 과목에 속하지 않습니다.");
        }
    }

    @Transactional
    public ChapterRow createChapter(long subjectId, ChapterInput in, long actorId) {
        subject(subjectId);
        checkTextbookOfSubject(subjectId, in.textbookId());
        int sort = mapper.maxChapterSort(subjectId, in.textbookId()) + 1;
        mapper.insertChapter(subjectId, in.textbookId(), in.title().trim(), in.description(), sort,
                in.curriculumVersion(), in.achievementCode(), actorId);
        return mapper.findChapter(mapper.lastInsertId());
    }

    @Transactional
    public ChapterRow updateChapter(long id, ChapterInput in, long actorId) {
        ChapterRow current = chapter(id);
        mapper.updateChapter(id, in.title() == null ? current.title() : in.title().trim(),
                in.description() == null ? current.description() : in.description(),
                in.useYn() == null ? current.useYn() : in.useYn(),
                in.curriculumVersion() == null ? current.curriculumVersion() : in.curriculumVersion(),
                in.achievementCode() == null ? current.achievementCode() : in.achievementCode(), actorId);
        return mapper.findChapter(id);
    }

    /** 교과서(또는 공통) 안 챕터 순서를 바꾼다. 범위의 모든 챕터 ID 를 새 순서대로 보내야 한다. */
    @Transactional
    public List<ChapterRow> reorder(long subjectId, Long textbookId, List<Long> chapterIds, long actorId) {
        checkTextbookOfSubject(subjectId, textbookId);
        List<ChapterRow> scope = mapper.findChapters(subjectId, textbookId == null ? "COMMON" : "TEXTBOOK", textbookId, true);
        Set<Long> expected = new HashSet<>(scope.stream().map(ChapterRow::chapterId).toList());
        if (chapterIds.size() != expected.size() || !expected.equals(new HashSet<>(chapterIds))) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "교과서 안의 모든 챕터를 빠짐없이 한 번씩 보내야 합니다.");
        }
        for (int i = 0; i < chapterIds.size(); i++) {
            mapper.updateChapterSort(chapterIds.get(i), i + 1, actorId);
        }
        return mapper.findChapters(subjectId, textbookId == null ? "COMMON" : "TEXTBOOK", textbookId, true);
    }
}
