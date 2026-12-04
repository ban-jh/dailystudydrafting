package com.dailystudy.api.user.student;

import com.dailystudy.api.admin.content.ContentMapper;
import com.dailystudy.api.admin.content.ContentMapper.ChoiceRow;
import com.dailystudy.api.admin.content.ContentMapper.QuestionRow;
import com.dailystudy.api.admin.content.ContentService;
import com.dailystudy.api.admin.content.ContentService.AttachmentView;
import com.dailystudy.api.admin.content.ContentService.MaterialView;
import com.dailystudy.api.admin.schedule.ScheduleMapper;
import com.dailystudy.api.common.cache.LearningCache;
import com.dailystudy.api.common.error.BusinessException;
import com.dailystudy.api.common.error.ErrorCode;
import com.dailystudy.api.common.response.PageQuery;
import com.dailystudy.api.common.response.PageResponse;
import com.dailystudy.api.common.security.AuthUser;
import com.dailystudy.api.common.time.AppClock;
import com.dailystudy.api.common.user.UserMapper;
import com.dailystudy.api.user.student.StudentMapper.AnswerRow;
import com.dailystudy.api.user.student.StudentMapper.AssignedItemRow;
import com.dailystudy.api.user.student.StudentMapper.AttemptRow;
import com.dailystudy.api.user.student.StudentMapper.CourseRow;
import com.dailystudy.api.user.student.StudentMapper.OpenChapterRow;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** 학생 학습: 오늘의 학습(ST-01), 과목·챕터(ST-02), 챕터 학습(ST-03), 문제 풀이·채점(ST-04), 결과(ST-05·06). */
@Service
public class StudyService {

    public enum TodayState { OK, CONSENT_PENDING, NO_COURSE, EMPTY }

    public record TodayItem(Long scheduleItemId, Long chapterId, String chapterTitle, Long subjectId, String subjectName,
            Long textbookId, String textbookName, boolean completed, boolean moved, LocalDate originalDate,
            int materialCount, int questionCount) {
    }

    public record EventNotice(String eventType, String title, LocalDate startDate, LocalDate endDate) {
    }

    public record TodayView(LocalDate date, TodayState state, List<TodayItem> items, int completedCount,
            List<EventNotice> events, String holidayName) {
    }

    public record SubjectView(Long subjectId, String subjectName, Long textbookId, String textbookName, String publisher) {
    }

    public record ChoiceView(Long choiceId, String label, String bodyMd) {
    }

    /** 풀이 전 문항: 정답·해설이 없다. */
    public record QuestionView(Long questionId, String questionSet, String questionType, String bodyMd,
            List<ChoiceView> choices, List<AttachmentView> attachments) {
    }

    public record ChapterView(Long chapterId, String chapterTitle, Long subjectId, String subjectName, String textbookName,
            Long packageId, Integer version, Long scheduleItemId, List<MaterialView> materials,
            List<QuestionView> checkQuestions) {
    }

    public record QuestionSetView(Long chapterId, Long packageId, Integer version, String questionSet,
            Map<String, Integer> countByType, List<QuestionView> questions) {
    }

    public record AnswerInput(Long questionId, Long choiceId, String answerText) {
    }

    public record CheckResult(Long questionId, boolean correct, Long correctChoiceId, String correctAnswerText,
            String explanationMd) {
    }

    public record SubmitResult(Long attemptId, int totalCount, int correctCount, int score, boolean duplicated) {
    }

    public record AttemptListItem(Long attemptId, LocalDateTime submittedAt, Long subjectId, String subjectName,
            Long chapterId, String chapterTitle, String questionSet, Integer correctCount, Integer totalCount,
            Integer score, Long scheduleItemId) {
    }

    public record ResultChoice(Long choiceId, String label, String bodyMd, boolean isCorrect) {
    }

    public record ResultQuestion(Long questionId, String questionType, String bodyMd, List<ResultChoice> choices,
            Long selectedChoiceId, String answerText, boolean correct, Long correctChoiceId, String correctAnswerText,
            String explanationMd, List<AttachmentView> attachments) {
    }

    public record AttemptDetail(Long attemptId, LocalDateTime submittedAt, Long chapterId, String chapterTitle,
            String subjectName, String questionSet, Integer version, Integer correctCount, Integer totalCount,
            Integer score, Long scheduleItemId, List<ResultQuestion> questions) {
    }

    private final StudentMapper mapper;
    private final ContentMapper contentMapper;
    private final ContentService contents;
    private final ScheduleMapper scheduleMapper;
    private final UserMapper users;
    private final AppClock clock;
    private final LearningCache cache;
    private final JsonMapper json;

    public StudyService(StudentMapper mapper, ContentMapper contentMapper, ContentService contents,
            ScheduleMapper scheduleMapper, UserMapper users, AppClock clock, LearningCache cache, JsonMapper json) {
        this.mapper = mapper;
        this.contentMapper = contentMapper;
        this.contents = contents;
        this.scheduleMapper = scheduleMapper;
        this.users = users;
        this.clock = clock;
        this.cache = cache;
        this.json = json;
    }

    String grade(long studentId) {
        UserMapper.StudentProfileRow profile = users.findStudentProfile(studentId);
        if (profile == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "학생 정보를 찾을 수 없습니다.");
        }
        return profile.grade();
    }

    // ---------------------------------------------------------------- ST-01 오늘의 학습

    /**
     * 11_화면컨텐츠 7.1: 동의 대기·과목 미등록 상태, 학년·게시·공개 시간, 수강 과목·교과서(또는 공통),
     * 개인 학습일 조정(빠진 항목 제외·옮겨 온 항목 추가), 사용 중지 제외, 항목별 완료(기본 세트 제출) 표시.
     */
    public TodayView today(AuthUser user) {
        LocalDate today = clock.today();
        if (user.isConsentPending()) {
            return new TodayView(today, TodayState.CONSENT_PENDING, List.of(), 0, List.of(), null);
        }
        long studentId = user.userId();
        String grade = grade(studentId);
        ScheduleMapper.DayRow day = scheduleMapper.findDay(today, grade);
        LocalTime now = clock.now().toLocalTime();
        boolean open = day == null || !day.publishTime().isAfter(now);
        String key = cache.todayKey(studentId, today + ":" + open);
        var cached = cache.get(key);
        if (cached.isPresent()) {
            return json.readValue(cached.get(), TodayView.class);
        }
        TodayView view = buildToday(studentId, grade, today, now);
        cache.put(key, json.writeValueAsString(view));
        return view;
    }

    private TodayView buildToday(long studentId, String grade, LocalDate today, LocalTime now) {
        List<EventNotice> events = mapper.findEvents(studentId, today, today).stream()
                .map(e -> new EventNotice(e.eventType(), e.title(), e.startDate(), e.endDate())).toList();
        String holiday = mapper.findHolidays(today, today).stream().findFirst().map(StudentMapper.HolidayRow::name).orElse(null);
        if (mapper.findCourses(studentId).isEmpty()) {
            return new TodayView(today, TodayState.NO_COURSE, List.of(), 0, events, holiday);
        }
        List<TodayItem> items = new ArrayList<>();
        for (AssignedItemRow r : mapper.findAssigned(studentId, grade, today, today)) {
            boolean beforePublish = !r.moved() && r.originalDate().equals(today) && r.publishTime().isAfter(now);
            if (beforePublish) {
                continue;
            }
            items.add(new TodayItem(r.scheduleItemId(), r.chapterId(), r.chapterTitle(), r.subjectId(), r.subjectName(),
                    r.textbookId(), r.textbookName(), r.completed(), r.moved(), r.moved() ? r.originalDate() : null,
                    r.materialCount(), r.questionCount()));
        }
        int completed = (int) items.stream().filter(TodayItem::completed).count();
        return new TodayView(today, items.isEmpty() ? TodayState.EMPTY : TodayState.OK, items, completed, events, holiday);
    }

    // ---------------------------------------------------------------- ST-02 과목·챕터

    public List<SubjectView> subjects(long studentId) {
        return mapper.findCourses(studentId).stream()
                .map(c -> new SubjectView(c.subjectId(), c.subjectName(), c.textbookId(), c.textbookName(), c.publisher()))
                .toList();
    }

    private CourseRow course(long studentId, long subjectId) {
        return mapper.findCourses(studentId).stream().filter(c -> c.subjectId() == subjectId).findFirst()
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "수강 과목이 아닙니다."));
    }

    public List<OpenChapterRow> chapters(long studentId, long subjectId) {
        course(studentId, subjectId);
        return mapper.findOpenChapters(studentId, grade(studentId), subjectId, null, clock.today(), clock.now().toLocalTime());
    }

    /** 학생이 열 수 있는 챕터인지 확인하고 현재 제공 버전을 돌려준다. 아니면 404(존재 여부를 숨긴다). */
    OpenChapterRow openChapter(long studentId, long chapterId) {
        Long subjectId = mapper.findChapterSubject(chapterId);
        if (subjectId == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "챕터를 찾을 수 없습니다.");
        }
        List<OpenChapterRow> rows = mapper.findOpenChapters(studentId, grade(studentId), subjectId, chapterId,
                clock.today(), clock.now().toLocalTime());
        if (rows.isEmpty()) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "챕터를 찾을 수 없습니다.");
        }
        return rows.get(0);
    }

    /** 오늘의 학습에서 시작한 경우의 스케줄 항목. 학생에게 배정된 항목이고 같은 챕터여야 한다. */
    private Long checkItem(long studentId, long chapterId, Long scheduleItemId) {
        if (scheduleItemId == null) {
            return null;
        }
        AssignedItemRow item = mapper.findAssignedItem(studentId, grade(studentId), scheduleItemId);
        if (item == null || item.chapterId() != chapterId || item.effectiveDate().isAfter(clock.today())) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "스케줄 항목이 올바르지 않습니다.");
        }
        return scheduleItemId;
    }

    // ---------------------------------------------------------------- ST-03 챕터 학습

    public ChapterView chapter(long studentId, long chapterId, Long scheduleItemId) {
        OpenChapterRow open = openChapter(studentId, chapterId);
        Long itemId = checkItem(studentId, chapterId, scheduleItemId);
        ContentMapper.ChapterRow chapter = contentMapper.findChapter(chapterId);
        return new ChapterView(chapterId, chapter.title(), chapter.subjectId(), chapter.subjectName(),
                chapter.textbookName(), open.packageId(), open.version(), itemId,
                contents.materialViews(open.packageId()), questionsWithoutAnswers(open.packageId(), "CHECK"));
    }

    private List<QuestionView> questionsWithoutAnswers(long packageId, String set) {
        return contents.questionViews(packageId, set).stream()
                .map(q -> new QuestionView(q.questionId(), q.questionSet(), q.questionType(), q.bodyMd(),
                        q.choices().stream().map(c -> new ChoiceView(c.choiceId(), c.label(), c.bodyMd())).toList(),
                        q.attachments()))
                .toList();
    }

    static String normalizeAnswer(String s) {
        return s == null ? "" : s.trim().replaceAll("\\s+", " ").toLowerCase();
    }

    /** 한 문항 채점. 객관식은 선택지 ID, 단답형은 공백·대소문자를 무시하고 비교한다. 미응답은 오답. */
    static boolean grade(QuestionRow q, List<ChoiceRow> choices, AnswerInput a) {
        if (a == null) {
            return false;
        }
        if ("MULTIPLE_CHOICE".equals(q.questionType())) {
            return a.choiceId() != null && choices.stream().anyMatch(c -> c.isCorrect() && c.choiceId().equals(a.choiceId()));
        }
        return a.answerText() != null && !a.answerText().isBlank()
                && normalizeAnswer(a.answerText()).equals(normalizeAnswer(q.answerText()));
    }

    /** 점수 = 맞힌 수 ÷ 전체 × 100, 반올림 (10_기획 8장) */
    static int score(int correct, int total) {
        return total == 0 ? 0 : (int) Math.round(correct * 100.0 / total);
    }

    private static Map<Long, AnswerInput> byQuestion(List<AnswerInput> answers) {
        Map<Long, AnswerInput> map = new HashMap<>();
        if (answers != null) {
            for (AnswerInput a : answers) {
                if (a != null && a.questionId() != null) {
                    map.put(a.questionId(), a);
                }
            }
        }
        return map;
    }

    /** 응답이 그 문항의 선택지를 가리키는지 확인한다(다른 문항 선택지를 보내면 미응답으로 본다). */
    private static Long validChoice(AnswerInput a, List<ChoiceRow> choices) {
        if (a == null || a.choiceId() == null) {
            return null;
        }
        return choices.stream().anyMatch(c -> c.choiceId().equals(a.choiceId())) ? a.choiceId() : null;
    }

    @Transactional
    public List<CheckResult> checkAnswers(long studentId, long chapterId, List<AnswerInput> answers) {
        OpenChapterRow open = openChapter(studentId, chapterId);
        Map<Long, List<ChoiceRow>> choices = contents.choicesByQuestion(open.packageId());
        Map<Long, AnswerInput> given = byQuestion(answers);
        List<CheckResult> results = new ArrayList<>();
        for (QuestionRow q : contentMapper.findQuestionsBySet(open.packageId(), "CHECK")) {
            if (!given.containsKey(q.questionId())) {
                continue;
            }
            AnswerInput a = given.get(q.questionId());
            List<ChoiceRow> cs = choices.getOrDefault(q.questionId(), List.of());
            boolean correct = grade(q, cs, a);
            mapper.insertAnswer(null, studentId, q.questionId(), validChoice(a, cs), trimmed(a.answerText()), correct);
            results.add(new CheckResult(q.questionId(), correct, correctChoice(cs), q.answerText(), q.explanationMd()));
        }
        if (results.isEmpty()) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "이 챕터의 기초 확인 문제에 대한 답을 보내세요.");
        }
        return results;
    }

    private static Long correctChoice(List<ChoiceRow> choices) {
        return choices.stream().filter(ChoiceRow::isCorrect).map(ChoiceRow::choiceId).findFirst().orElse(null);
    }

    private static String trimmed(String s) {
        if (s == null || s.isBlank()) {
            return null;
        }
        String t = s.trim();
        return t.length() > 200 ? t.substring(0, 200) : t;
    }

    // ---------------------------------------------------------------- ST-04 문제 풀이

    private static void checkSet(String set) {
        if (!"BASIC".equals(set) && !"ADVANCED".equals(set)) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "문항 세트는 BASIC 또는 ADVANCED 입니다.");
        }
    }

    public QuestionSetView questions(long studentId, long chapterId, String set) {
        checkSet(set);
        OpenChapterRow open = openChapter(studentId, chapterId);
        List<QuestionView> questions = questionsWithoutAnswers(open.packageId(), set);
        Map<String, Integer> countByType = new LinkedHashMap<>();
        questions.forEach(q -> countByType.merge(q.questionType(), 1, Integer::sum));
        return new QuestionSetView(chapterId, open.packageId(), open.version(), set, countByType, questions);
    }

    /**
     * 세트 단위 제출·채점(11_화면컨텐츠 7.2). 제출 당시 버전(현재 제공 버전)과 스케줄 항목을 기록한다.
     * 같은 Idempotency-Key 재전송은 처음 결과를 돌려준다(1건만 저장).
     * 풀던 중 버전이 바뀌었으면(packageId 불일치) 409 로 알려 다시 불러오게 한다.
     */
    @Transactional
    public SubmitResult submit(long studentId, long chapterId, String set, Long packageId, List<AnswerInput> answers,
            Long scheduleItemId, String idempotencyKey) {
        checkSet(set);
        if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.length() > 64) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "Idempotency-Key 헤더(64자 이하)가 필요합니다.");
        }
        Long previous = mapper.findAttemptIdByKey(studentId, idempotencyKey);
        if (previous != null) {
            return duplicated(studentId, previous);
        }
        OpenChapterRow open = openChapter(studentId, chapterId);
        if (packageId != null && !packageId.equals(open.packageId())) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "문제가 수정되었습니다. 문제를 다시 불러와 풀어 주세요.");
        }
        Long itemId = checkItem(studentId, chapterId, scheduleItemId);
        List<QuestionRow> questions = contentMapper.findQuestionsBySet(open.packageId(), set);
        if (questions.isEmpty()) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "문항이 없습니다.");
        }
        Map<Long, List<ChoiceRow>> choices = contents.choicesByQuestion(open.packageId());
        Map<Long, AnswerInput> given = byQuestion(answers);
        int correct = 0;
        List<Object[]> rows = new ArrayList<>();
        for (QuestionRow q : questions) {
            AnswerInput a = given.get(q.questionId());
            List<ChoiceRow> cs = choices.getOrDefault(q.questionId(), List.of());
            boolean ok = grade(q, cs, a);
            if (ok) correct++;
            rows.add(new Object[] {q.questionId(), validChoice(a, cs), a == null ? null : trimmed(a.answerText()), ok});
        }
        int total = questions.size();
        int score = score(correct, total);
        try {
            mapper.insertAttempt(studentId, chapterId, open.packageId(), set, itemId, total, correct, score, idempotencyKey);
        } catch (DuplicateKeyException e) {
            return duplicated(studentId, mapper.findAttemptIdByKey(studentId, idempotencyKey));
        }
        long attemptId = mapper.lastInsertId();
        for (Object[] r : rows) {
            mapper.insertAnswer(attemptId, studentId, (Long) r[0], (Long) r[1], (String) r[2], (Boolean) r[3]);
        }
        cache.bumpStudent(studentId);
        return new SubmitResult(attemptId, total, correct, score, false);
    }

    private SubmitResult duplicated(long studentId, long attemptId) {
        AttemptRow a = mapper.findAttempt(studentId, attemptId);
        return new SubmitResult(a.attemptId(), a.totalCount(), a.correctCount(), a.score(), true);
    }

    // ---------------------------------------------------------------- ST-05·06 결과

    public PageResponse<AttemptListItem> attempts(long studentId, LocalDate from, LocalDate to, Long subjectId,
            PageQuery q) {
        List<AttemptListItem> items = mapper.findAttempts(studentId, from, to, subjectId, q.limit(), q.offset()).stream()
                .map(a -> new AttemptListItem(a.attemptId(), a.submittedAt(), a.subjectId(), a.subjectName(), a.chapterId(),
                        a.chapterTitle(), a.questionSet(), a.correctCount(), a.totalCount(), a.score(), a.scheduleItemId()))
                .toList();
        return PageResponse.of(items, mapper.countAttempts(studentId, from, to, subjectId), q);
    }

    /** 제출 당시 버전의 문항·정답·해설과 내 답. 본인 기록만(다른 학생 기록은 404). */
    public AttemptDetail attempt(long studentId, long attemptId) {
        AttemptRow a = mapper.findAttempt(studentId, attemptId);
        if (a == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "풀이 기록을 찾을 수 없습니다.");
        }
        Map<Long, AnswerRow> answers = new HashMap<>();
        mapper.findAnswers(attemptId).forEach(r -> answers.put(r.questionId(), r));
        Map<Long, List<ChoiceRow>> choices = contents.choicesByQuestion(a.packageId());
        Map<Long, List<AttachmentView>> attachments = contents.attachments("QUESTION",
                contentMapper.findQuestionsBySet(a.packageId(), a.questionSet()).stream().map(QuestionRow::questionId).toList());
        List<ResultQuestion> questions = new ArrayList<>();
        for (QuestionRow q : contentMapper.findQuestionsBySet(a.packageId(), a.questionSet())) {
            AnswerRow mine = answers.get(q.questionId());
            List<ChoiceRow> cs = choices.getOrDefault(q.questionId(), List.of());
            questions.add(new ResultQuestion(q.questionId(), q.questionType(), q.bodyMd(),
                    cs.stream().map(c -> new ResultChoice(c.choiceId(), c.label(), c.bodyMd(), c.isCorrect())).toList(),
                    mine == null ? null : mine.selectedChoiceId(), mine == null ? null : mine.answerText(),
                    mine != null && mine.isCorrect(), correctChoice(cs), q.answerText(), q.explanationMd(),
                    attachments.getOrDefault(q.questionId(), List.of())));
        }
        return new AttemptDetail(a.attemptId(), a.submittedAt(), a.chapterId(), a.chapterTitle(), a.subjectName(),
                a.questionSet(), a.version(), a.correctCount(), a.totalCount(), a.score(), a.scheduleItemId(), questions);
    }
}
