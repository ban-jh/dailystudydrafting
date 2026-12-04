package com.dailystudy.api.user.student;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** 학생 기능 조회·변경. 모든 쿼리는 학생 ID 로 범위를 묶는다(권한 3단계: 본인 데이터만). */
@Mapper
public interface StudentMapper {

    record CourseRow(Long subjectId, String subjectName, Integer subjectSort, Long textbookId, String textbookName,
            String publisher) {
    }

    record OptionRow(Long subjectId, String subjectName, Integer subjectSort, Long textbookId, String publisher,
            String textbookName) {
    }

    /** 학생에게 배정된(게시된) 스케줄 항목. effectiveDate = 개인 조정 반영 날짜 */
    record AssignedItemRow(Long scheduleItemId, Long scheduleDayId, LocalDate originalDate, LocalDate effectiveDate,
            boolean moved, LocalTime publishTime, Integer sortOrder, Long chapterId, String chapterTitle, Long subjectId,
            String subjectName, Long textbookId, String textbookName, boolean completed, Integer materialCount,
            Integer questionCount) {
    }

    record OpenChapterRow(Long chapterId, String title, String description, Integer sortOrder, Long textbookId, String textbookName,
            Long packageId, Integer version, Integer materialCount, Integer checkCount, Integer basicCount,
            Integer advancedCount, Integer attemptCount) {
    }

    record EventRow(Long eventId, String eventType, String title, LocalDate startDate, LocalDate endDate, String subjects) {
    }

    record HolidayRow(LocalDate holidayDate, String name, String holidayType) {
    }

    record AttemptRow(Long attemptId, Long chapterId, String chapterTitle, Long subjectId, String subjectName,
            Long packageId, Integer version, String questionSet, Long scheduleItemId, Integer totalCount,
            Integer correctCount, Integer score, LocalDateTime submittedAt) {
    }

    record AnswerRow(Long answerId, Long questionId, Long selectedChoiceId, String answerText, boolean isCorrect) {
    }

    record LinkRow(Long linkId, Long studentId, Long parentId, String parentName, String parentEmail, String studentName,
            String status, LocalDateTime consentGivenAt, LocalDateTime linkedAt, LocalDateTime createdAt) {
    }

    record LinkCodeRow(Long studentId, String code, LocalDateTime expiresAt) {
    }

    record OverrideRow(Long overrideId, Long scheduleItemId, LocalDate originalDate, LocalDate movedDate) {
    }

    @Select("SELECT LAST_INSERT_ID()")
    long lastInsertId();

    // ---------------------------------------------------------------- 수강 과목

    @Select("""
            SELECT sc.SUBJECT_ID, s.NAME AS SUBJECT_NAME, s.SORT_ORDER AS SUBJECT_SORT, sc.TEXTBOOK_ID,
                   t.NAME AS TEXTBOOK_NAME, t.PUBLISHER
            FROM STUDENT_COURSE sc JOIN SUBJECT s ON s.SUBJECT_ID = sc.SUBJECT_ID
            LEFT JOIN TEXTBOOK t ON t.TEXTBOOK_ID = sc.TEXTBOOK_ID
            WHERE sc.STUDENT_ID = #{studentId} AND s.USE_YN = 'Y'
            ORDER BY s.SORT_ORDER, s.SUBJECT_ID
            """)
    List<CourseRow> findCourses(long studentId);

    @Select("""
            SELECT s.SUBJECT_ID, s.NAME AS SUBJECT_NAME, s.SORT_ORDER AS SUBJECT_SORT, t.TEXTBOOK_ID, t.PUBLISHER,
                   t.NAME AS TEXTBOOK_NAME
            FROM SUBJECT s LEFT JOIN TEXTBOOK t ON t.SUBJECT_ID = s.SUBJECT_ID AND t.USE_YN = 'Y'
            WHERE s.GRADE = #{grade} AND s.USE_YN = 'Y'
            ORDER BY s.SORT_ORDER, s.SUBJECT_ID, t.SORT_ORDER, t.TEXTBOOK_ID
            """)
    List<OptionRow> findCourseOptions(String grade);

    @Delete("DELETE FROM STUDENT_COURSE WHERE STUDENT_ID = #{studentId}")
    void deleteCourses(long studentId);

    @Insert("""
            INSERT INTO STUDENT_COURSE (STUDENT_ID, SUBJECT_ID, TEXTBOOK_ID, CREATED_BY)
            VALUES (#{studentId}, #{subjectId}, #{textbookId}, #{studentId})
            """)
    void insertCourse(@Param("studentId") long studentId, @Param("subjectId") long subjectId,
            @Param("textbookId") Long textbookId);

    // ---------------------------------------------------------------- 배정 학습(오늘의 학습·달력)

    String SCOPE_JOIN = """
            JOIN CHAPTER c ON c.CHAPTER_ID = i.CHAPTER_ID AND c.USE_YN = 'Y'
            JOIN SUBJECT s ON s.SUBJECT_ID = c.SUBJECT_ID AND s.USE_YN = 'Y'
            LEFT JOIN TEXTBOOK t ON t.TEXTBOOK_ID = c.TEXTBOOK_ID
            JOIN STUDENT_COURSE sc ON sc.STUDENT_ID = #{studentId} AND sc.SUBJECT_ID = c.SUBJECT_ID
                 AND (c.TEXTBOOK_ID IS NULL OR c.TEXTBOOK_ID = sc.TEXTBOOK_ID)
            JOIN CONTENT_PACKAGE cur ON cur.CHAPTER_ID = c.CHAPTER_ID AND cur.IS_CURRENT_APPROVED = 1
                 AND cur.REVIEW_STATUS = 'APPROVED' AND cur.COMPLETENESS = 'COMPLETE'
            """;

    @Select("""
            SELECT i.SCHEDULE_ITEM_ID, d.SCHEDULE_DAY_ID, d.STUDY_DATE AS ORIGINAL_DATE,
                   COALESCE(o.MOVED_DATE, d.STUDY_DATE) AS EFFECTIVE_DATE, (o.OVERRIDE_ID IS NOT NULL) AS MOVED,
                   d.PUBLISH_TIME, i.SORT_ORDER, c.CHAPTER_ID, c.TITLE AS CHAPTER_TITLE, s.SUBJECT_ID,
                   s.NAME AS SUBJECT_NAME, c.TEXTBOOK_ID, t.NAME AS TEXTBOOK_NAME,
                   EXISTS (SELECT 1 FROM QUIZ_ATTEMPT a WHERE a.STUDENT_ID = #{studentId}
                           AND a.SCHEDULE_ITEM_ID = i.SCHEDULE_ITEM_ID AND a.QUESTION_SET = 'BASIC') AS COMPLETED,
                   (SELECT COUNT(*) FROM MATERIAL m WHERE m.PACKAGE_ID = cur.PACKAGE_ID) AS MATERIAL_COUNT,
                   (SELECT COUNT(*) FROM QUESTION q WHERE q.PACKAGE_ID = cur.PACKAGE_ID) AS QUESTION_COUNT
            FROM SCHEDULE_ITEM i
            JOIN SCHEDULE_DAY d ON d.SCHEDULE_DAY_ID = i.SCHEDULE_DAY_ID AND d.STATUS = 'PUBLISHED' AND d.GRADE = #{grade}
            """ + SCOPE_JOIN + """
            LEFT JOIN SCHEDULE_OVERRIDE o ON o.STUDENT_ID = #{studentId} AND o.SCHEDULE_ITEM_ID = i.SCHEDULE_ITEM_ID
            WHERE COALESCE(o.MOVED_DATE, d.STUDY_DATE) BETWEEN #{from} AND #{to}
            ORDER BY EFFECTIVE_DATE, d.STUDY_DATE, i.SORT_ORDER, i.SCHEDULE_ITEM_ID
            """)
    List<AssignedItemRow> findAssigned(@Param("studentId") long studentId, @Param("grade") String grade,
            @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Select("""
            SELECT i.SCHEDULE_ITEM_ID, d.SCHEDULE_DAY_ID, d.STUDY_DATE AS ORIGINAL_DATE,
                   COALESCE(o.MOVED_DATE, d.STUDY_DATE) AS EFFECTIVE_DATE, (o.OVERRIDE_ID IS NOT NULL) AS MOVED,
                   d.PUBLISH_TIME, i.SORT_ORDER, c.CHAPTER_ID, c.TITLE AS CHAPTER_TITLE, s.SUBJECT_ID,
                   s.NAME AS SUBJECT_NAME, c.TEXTBOOK_ID, t.NAME AS TEXTBOOK_NAME,
                   EXISTS (SELECT 1 FROM QUIZ_ATTEMPT a WHERE a.STUDENT_ID = #{studentId}
                           AND a.SCHEDULE_ITEM_ID = i.SCHEDULE_ITEM_ID AND a.QUESTION_SET = 'BASIC') AS COMPLETED,
                   (SELECT COUNT(*) FROM MATERIAL m WHERE m.PACKAGE_ID = cur.PACKAGE_ID) AS MATERIAL_COUNT,
                   (SELECT COUNT(*) FROM QUESTION q WHERE q.PACKAGE_ID = cur.PACKAGE_ID) AS QUESTION_COUNT
            FROM SCHEDULE_ITEM i
            JOIN SCHEDULE_DAY d ON d.SCHEDULE_DAY_ID = i.SCHEDULE_DAY_ID AND d.STATUS = 'PUBLISHED' AND d.GRADE = #{grade}
            """ + SCOPE_JOIN + """
            LEFT JOIN SCHEDULE_OVERRIDE o ON o.STUDENT_ID = #{studentId} AND o.SCHEDULE_ITEM_ID = i.SCHEDULE_ITEM_ID
            WHERE i.SCHEDULE_ITEM_ID = #{itemId}
            """)
    AssignedItemRow findAssignedItem(@Param("studentId") long studentId, @Param("grade") String grade,
            @Param("itemId") long itemId);

    /** 학생이 열 수 있는 챕터: 학생 학년의 게시된 스케줄에 이미 공개된 적이 있거나, 학생이 오늘 이전으로 옮겨 온 항목 */
    String OPEN_CONDITION = """
            EXISTS (
              SELECT 1 FROM SCHEDULE_ITEM i
              JOIN SCHEDULE_DAY d ON d.SCHEDULE_DAY_ID = i.SCHEDULE_DAY_ID AND d.STATUS = 'PUBLISHED' AND d.GRADE = #{grade}
              LEFT JOIN SCHEDULE_OVERRIDE o ON o.STUDENT_ID = #{studentId} AND o.SCHEDULE_ITEM_ID = i.SCHEDULE_ITEM_ID
              WHERE i.CHAPTER_ID = c.CHAPTER_ID
                AND (d.STUDY_DATE &lt; #{today} OR (d.STUDY_DATE = #{today} AND d.PUBLISH_TIME &lt;= #{nowTime})
                     OR o.MOVED_DATE &lt;= #{today}))
            """;

    @Select("""
            <script>
            SELECT c.CHAPTER_ID, c.TITLE, c.DESCRIPTION, c.SORT_ORDER, c.TEXTBOOK_ID, t.NAME AS TEXTBOOK_NAME, cur.PACKAGE_ID, cur.VERSION,
                   (SELECT COUNT(*) FROM MATERIAL m WHERE m.PACKAGE_ID = cur.PACKAGE_ID) AS MATERIAL_COUNT,
                   (SELECT COUNT(*) FROM QUESTION q WHERE q.PACKAGE_ID = cur.PACKAGE_ID AND q.QUESTION_SET = 'CHECK') AS CHECK_COUNT,
                   (SELECT COUNT(*) FROM QUESTION q WHERE q.PACKAGE_ID = cur.PACKAGE_ID AND q.QUESTION_SET = 'BASIC') AS BASIC_COUNT,
                   (SELECT COUNT(*) FROM QUESTION q WHERE q.PACKAGE_ID = cur.PACKAGE_ID AND q.QUESTION_SET = 'ADVANCED') AS ADVANCED_COUNT,
                   (SELECT COUNT(*) FROM QUIZ_ATTEMPT a WHERE a.STUDENT_ID = #{studentId} AND a.CHAPTER_ID = c.CHAPTER_ID) AS ATTEMPT_COUNT
            FROM CHAPTER c
            LEFT JOIN TEXTBOOK t ON t.TEXTBOOK_ID = c.TEXTBOOK_ID
            JOIN STUDENT_COURSE sc ON sc.STUDENT_ID = #{studentId} AND sc.SUBJECT_ID = c.SUBJECT_ID
                 AND (c.TEXTBOOK_ID IS NULL OR c.TEXTBOOK_ID = sc.TEXTBOOK_ID)
            JOIN CONTENT_PACKAGE cur ON cur.CHAPTER_ID = c.CHAPTER_ID AND cur.IS_CURRENT_APPROVED = 1
                 AND cur.REVIEW_STATUS = 'APPROVED' AND cur.COMPLETENESS = 'COMPLETE'
            WHERE c.SUBJECT_ID = #{subjectId} AND c.USE_YN = 'Y'
              <if test="chapterId != null">AND c.CHAPTER_ID = #{chapterId}</if>
              AND """ + " " + OPEN_CONDITION + """
            ORDER BY c.TEXTBOOK_ID IS NULL DESC, c.SORT_ORDER, c.CHAPTER_ID
            </script>
            """)
    List<OpenChapterRow> findOpenChapters(@Param("studentId") long studentId, @Param("grade") String grade,
            @Param("subjectId") long subjectId, @Param("chapterId") Long chapterId, @Param("today") LocalDate today,
            @Param("nowTime") LocalTime nowTime);

    @Select("SELECT SUBJECT_ID FROM CHAPTER WHERE CHAPTER_ID = #{chapterId}")
    Long findChapterSubject(long chapterId);

    // ---------------------------------------------------------------- 학생 일정·공휴일

    @Select("""
            SELECT EVENT_ID, EVENT_TYPE, TITLE, START_DATE, END_DATE, SUBJECTS FROM STUDENT_EVENT
            WHERE STUDENT_ID = #{studentId} AND START_DATE <= #{to} AND END_DATE >= #{from}
            ORDER BY START_DATE, EVENT_ID
            """)
    List<EventRow> findEvents(@Param("studentId") long studentId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Select("SELECT EVENT_ID, EVENT_TYPE, TITLE, START_DATE, END_DATE, SUBJECTS FROM STUDENT_EVENT WHERE EVENT_ID = #{eventId} AND STUDENT_ID = #{studentId}")
    EventRow findEvent(@Param("studentId") long studentId, @Param("eventId") long eventId);

    @Insert("""
            INSERT INTO STUDENT_EVENT (STUDENT_ID, EVENT_TYPE, TITLE, START_DATE, END_DATE, SUBJECTS, CREATED_BY)
            VALUES (#{studentId}, #{type}, #{title}, #{start}, #{end}, #{subjects}, #{studentId})
            """)
    void insertEvent(@Param("studentId") long studentId, @Param("type") String type, @Param("title") String title,
            @Param("start") LocalDate start, @Param("end") LocalDate end, @Param("subjects") String subjects);

    @Update("""
            UPDATE STUDENT_EVENT SET EVENT_TYPE = #{type}, TITLE = #{title}, START_DATE = #{start}, END_DATE = #{end},
                   SUBJECTS = #{subjects}, UPDATED_BY = #{studentId}
            WHERE EVENT_ID = #{eventId} AND STUDENT_ID = #{studentId}
            """)
    int updateEvent(@Param("studentId") long studentId, @Param("eventId") long eventId, @Param("type") String type,
            @Param("title") String title, @Param("start") LocalDate start, @Param("end") LocalDate end,
            @Param("subjects") String subjects);

    @Delete("DELETE FROM STUDENT_EVENT WHERE EVENT_ID = #{eventId} AND STUDENT_ID = #{studentId}")
    int deleteEvent(@Param("studentId") long studentId, @Param("eventId") long eventId);

    @Select("""
            SELECT HOLIDAY_DATE, NAME, HOLIDAY_TYPE FROM HOLIDAY
            WHERE APPLY_YN = 'Y' AND HOLIDAY_DATE BETWEEN #{from} AND #{to} ORDER BY HOLIDAY_DATE
            """)
    List<HolidayRow> findHolidays(@Param("from") LocalDate from, @Param("to") LocalDate to);

    // ---------------------------------------------------------------- 개인 학습일 조정

    @Select("""
            SELECT OVERRIDE_ID, SCHEDULE_ITEM_ID, ORIGINAL_DATE, MOVED_DATE FROM SCHEDULE_OVERRIDE
            WHERE STUDENT_ID = #{studentId} AND SCHEDULE_ITEM_ID = #{itemId}
            """)
    OverrideRow findOverride(@Param("studentId") long studentId, @Param("itemId") long itemId);

    @Insert("""
            INSERT INTO SCHEDULE_OVERRIDE (STUDENT_ID, SCHEDULE_ITEM_ID, ORIGINAL_DATE, MOVED_DATE, CREATED_BY)
            VALUES (#{studentId}, #{itemId}, #{originalDate}, #{movedDate}, #{studentId})
            ON DUPLICATE KEY UPDATE MOVED_DATE = VALUES(MOVED_DATE), UPDATED_BY = #{studentId}
            """)
    void upsertOverride(@Param("studentId") long studentId, @Param("itemId") long itemId,
            @Param("originalDate") LocalDate originalDate, @Param("movedDate") LocalDate movedDate);

    @Delete("DELETE FROM SCHEDULE_OVERRIDE WHERE STUDENT_ID = #{studentId} AND SCHEDULE_ITEM_ID = #{itemId}")
    int deleteOverride(@Param("studentId") long studentId, @Param("itemId") long itemId);

    /** 학년 변경 시 다른 학년 스케줄 항목에 대한 조정을 지운다. */
    @Delete("""
            DELETE o FROM SCHEDULE_OVERRIDE o
            JOIN SCHEDULE_ITEM i ON i.SCHEDULE_ITEM_ID = o.SCHEDULE_ITEM_ID
            JOIN SCHEDULE_DAY d ON d.SCHEDULE_DAY_ID = i.SCHEDULE_DAY_ID
            WHERE o.STUDENT_ID = #{studentId} AND d.GRADE <> #{grade}
            """)
    int deleteOverridesOutsideGrade(@Param("studentId") long studentId, @Param("grade") String grade);

    // ---------------------------------------------------------------- 풀이

    @Insert("""
            INSERT INTO QUIZ_ATTEMPT (STUDENT_ID, CHAPTER_ID, PACKAGE_ID, QUESTION_SET, SCHEDULE_ITEM_ID, TOTAL_COUNT,
                                      CORRECT_COUNT, SCORE, IDEMPOTENCY_KEY, SUBMITTED_AT, CREATED_BY)
            VALUES (#{studentId}, #{chapterId}, #{packageId}, #{set}, #{itemId}, #{total}, #{correct}, #{score}, #{key},
                    NOW(), #{studentId})
            """)
    void insertAttempt(@Param("studentId") long studentId, @Param("chapterId") long chapterId,
            @Param("packageId") long packageId, @Param("set") String set, @Param("itemId") Long itemId,
            @Param("total") int total, @Param("correct") int correct, @Param("score") int score, @Param("key") String key);

    @Select("SELECT ATTEMPT_ID FROM QUIZ_ATTEMPT WHERE STUDENT_ID = #{studentId} AND IDEMPOTENCY_KEY = #{key}")
    Long findAttemptIdByKey(@Param("studentId") long studentId, @Param("key") String key);

    @Insert("""
            INSERT INTO ATTEMPT_ANSWER (ATTEMPT_ID, STUDENT_ID, QUESTION_ID, SELECTED_CHOICE_ID, ANSWER_TEXT, IS_CORRECT,
                                        ANSWERED_AT, CREATED_BY)
            VALUES (#{attemptId}, #{studentId}, #{questionId}, #{choiceId}, #{answerText}, #{correct}, NOW(), #{studentId})
            """)
    void insertAnswer(@Param("attemptId") Long attemptId, @Param("studentId") long studentId,
            @Param("questionId") long questionId, @Param("choiceId") Long choiceId, @Param("answerText") String answerText,
            @Param("correct") boolean correct);

    String ATTEMPT_SELECT = """
            SELECT a.ATTEMPT_ID, a.CHAPTER_ID, c.TITLE AS CHAPTER_TITLE, s.SUBJECT_ID, s.NAME AS SUBJECT_NAME, a.PACKAGE_ID,
                   p.VERSION, a.QUESTION_SET, a.SCHEDULE_ITEM_ID, a.TOTAL_COUNT, a.CORRECT_COUNT, a.SCORE, a.SUBMITTED_AT
            FROM QUIZ_ATTEMPT a
            JOIN CHAPTER c ON c.CHAPTER_ID = a.CHAPTER_ID
            JOIN SUBJECT s ON s.SUBJECT_ID = c.SUBJECT_ID
            JOIN CONTENT_PACKAGE p ON p.PACKAGE_ID = a.PACKAGE_ID
            """;

    String ATTEMPT_FILTER = """
            WHERE a.STUDENT_ID = #{studentId}
              <if test="from != null">AND a.SUBMITTED_AT &gt;= #{from}</if>
              <if test="to != null">AND a.SUBMITTED_AT &lt; DATE_ADD(#{to}, INTERVAL 1 DAY)</if>
              <if test="subjectId != null">AND c.SUBJECT_ID = #{subjectId}</if>
            """;

    @Select("<script>" + ATTEMPT_SELECT + ATTEMPT_FILTER + """
            ORDER BY a.SUBMITTED_AT DESC, a.ATTEMPT_ID DESC LIMIT #{limit} OFFSET #{offset}
            </script>
            """)
    List<AttemptRow> findAttempts(@Param("studentId") long studentId, @Param("from") LocalDate from,
            @Param("to") LocalDate to, @Param("subjectId") Long subjectId, @Param("limit") int limit,
            @Param("offset") int offset);

    @Select("<script>SELECT COUNT(*) FROM QUIZ_ATTEMPT a JOIN CHAPTER c ON c.CHAPTER_ID = a.CHAPTER_ID " + ATTEMPT_FILTER + "</script>")
    long countAttempts(@Param("studentId") long studentId, @Param("from") LocalDate from, @Param("to") LocalDate to,
            @Param("subjectId") Long subjectId);

    @Select(ATTEMPT_SELECT + " WHERE a.ATTEMPT_ID = #{attemptId} AND a.STUDENT_ID = #{studentId}")
    AttemptRow findAttempt(@Param("studentId") long studentId, @Param("attemptId") long attemptId);

    @Select("""
            SELECT ANSWER_ID, QUESTION_ID, SELECTED_CHOICE_ID, ANSWER_TEXT, IS_CORRECT FROM ATTEMPT_ANSWER
            WHERE ATTEMPT_ID = #{attemptId} ORDER BY ANSWER_ID
            """)
    List<AnswerRow> findAnswers(long attemptId);

    // ---------------------------------------------------------------- 보호자 연결

    String LINK_SELECT = """
            SELECT g.LINK_ID, g.STUDENT_ID, g.PARENT_ID, pu.NAME AS PARENT_NAME, pu.EMAIL AS PARENT_EMAIL,
                   su.NAME AS STUDENT_NAME, g.STATUS, g.CONSENT_GIVEN_AT, g.LINKED_AT, g.CREATED_AT
            FROM GUARDIAN_LINK g JOIN `USER` pu ON pu.USER_ID = g.PARENT_ID JOIN `USER` su ON su.USER_ID = g.STUDENT_ID
            """;

    @Select(LINK_SELECT + " WHERE g.STUDENT_ID = #{studentId} AND g.STATUS IN ('PENDING', 'LINKED') ORDER BY g.LINK_ID")
    List<LinkRow> findLinksOfStudent(long studentId);

    @Select(LINK_SELECT + " WHERE g.PARENT_ID = #{parentId} AND g.STATUS IN ('PENDING', 'LINKED') ORDER BY g.LINK_ID")
    List<LinkRow> findLinksOfParent(long parentId);

    @Select(LINK_SELECT + " WHERE g.LINK_ID = #{linkId} FOR UPDATE")
    LinkRow lockLink(long linkId);

    @Select(LINK_SELECT + " WHERE g.STUDENT_ID = #{studentId} AND g.PARENT_ID = #{parentId}")
    LinkRow findLink(@Param("studentId") long studentId, @Param("parentId") long parentId);

    @Select("SELECT COUNT(*) FROM GUARDIAN_LINK WHERE STUDENT_ID = #{studentId} AND STATUS = 'LINKED'")
    int countLinkedGuardians(long studentId);

    @Select("SELECT COUNT(*) FROM GUARDIAN_LINK WHERE PARENT_ID = #{parentId} AND STATUS = 'LINKED'")
    int countLinkedChildren(long parentId);

    @Select("SELECT COUNT(*) > 0 FROM GUARDIAN_LINK WHERE STUDENT_ID = #{studentId} AND PARENT_ID = #{parentId} AND STATUS = 'LINKED'")
    boolean isLinked(@Param("studentId") long studentId, @Param("parentId") long parentId);

    @Insert("""
            INSERT INTO GUARDIAN_LINK (STUDENT_ID, PARENT_ID, STATUS, CREATED_BY)
            VALUES (#{studentId}, #{parentId}, 'PENDING', #{parentId})
            ON DUPLICATE KEY UPDATE STATUS = 'PENDING', LINKED_AT = NULL, UNLINKED_AT = NULL, CONSENT_GIVEN_AT = NULL,
                                    UPDATED_BY = #{parentId}
            """)
    void upsertPendingLink(@Param("studentId") long studentId, @Param("parentId") long parentId);

    @Update("""
            UPDATE GUARDIAN_LINK SET STATUS = #{status},
                   LINKED_AT = CASE WHEN #{status} = 'LINKED' THEN NOW() ELSE LINKED_AT END,
                   UNLINKED_AT = CASE WHEN #{status} = 'UNLINKED' THEN NOW() ELSE UNLINKED_AT END,
                   UPDATED_BY = #{actorId}
            WHERE LINK_ID = #{linkId}
            """)
    void updateLinkStatus(@Param("linkId") long linkId, @Param("status") String status, @Param("actorId") long actorId);

    @Update("UPDATE GUARDIAN_LINK SET CONSENT_GIVEN_AT = NOW(), UPDATED_BY = #{actorId} WHERE LINK_ID = #{linkId}")
    void markConsent(@Param("linkId") long linkId, @Param("actorId") long actorId);

    @Select("SELECT STUDENT_ID, CODE, EXPIRES_AT FROM LINK_CODE WHERE STUDENT_ID = #{studentId}")
    LinkCodeRow findLinkCode(long studentId);

    @Select("SELECT STUDENT_ID, CODE, EXPIRES_AT FROM LINK_CODE WHERE CODE = #{code}")
    LinkCodeRow findLinkCodeByCode(String code);

    @Insert("""
            INSERT INTO LINK_CODE (STUDENT_ID, CODE, EXPIRES_AT, CREATED_BY) VALUES (#{studentId}, #{code}, #{expiresAt}, #{studentId})
            ON DUPLICATE KEY UPDATE CODE = VALUES(CODE), EXPIRES_AT = VALUES(EXPIRES_AT), UPDATED_BY = #{studentId}
            """)
    void upsertLinkCode(@Param("studentId") long studentId, @Param("code") String code,
            @Param("expiresAt") LocalDateTime expiresAt);
}
