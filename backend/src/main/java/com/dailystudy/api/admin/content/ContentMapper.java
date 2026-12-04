package com.dailystudy.api.admin.content;

import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** 과목·교과서·챕터, 콘텐츠 묶음(버전)·학습자료·문항·선택지·첨부·검수 이력. 관리자와 학생 기능이 함께 쓴다. */
@Mapper
public interface ContentMapper {

    // ---------------------------------------------------------------- 행

    record SubjectRow(Long subjectId, String name, String schoolLevel, String grade, Integer sortOrder, String useYn,
            Integer textbookCount, Integer chapterCount) {
    }

    record TextbookRow(Long textbookId, Long subjectId, String publisher, String name, Integer sortOrder, String useYn) {
    }

    record ChapterRow(Long chapterId, Long subjectId, String subjectName, String schoolLevel, String grade,
            Long textbookId, String textbookName, String title, String description, Integer sortOrder, String useYn,
            String curriculumVersion, String achievementCode) {
    }

    record PackageRow(Long packageId, Long chapterId, Integer version, String sourceType, String completeness,
            String missingItems, String reviewStatus, Long approvedBy, LocalDateTime approvedAt,
            boolean isCurrentApproved, LocalDateTime createdAt, LocalDateTime updatedAt) {
    }

    record PackageSummaryRow(Long packageId, Long chapterId, Integer version, String sourceType, String completeness,
            String reviewStatus, boolean isCurrentApproved, LocalDateTime approvedAt, LocalDateTime createdAt,
            Integer materialCount, Integer checkCount, Integer basicCount, Integer advancedCount) {
    }

    record MaterialRow(Long materialId, Long packageId, String title, String bodyMd, String source, Integer sortOrder) {
    }

    record QuestionRow(Long questionId, Long packageId, String questionSet, String questionType, String bodyMd,
            String answerText, String explanationMd, Integer difficulty, String source, Integer sortOrder) {
    }

    record ChoiceRow(Long choiceId, Long questionId, String label, String bodyMd, boolean isCorrect, Integer sortOrder) {
    }

    record AttachmentRow(Long attachmentId, String ownerType, Long ownerId, String filePath, String mimeType,
            Integer size, String altText) {
    }

    record ReviewRow(Long reviewId, Long packageId, String action, String comment, Long reviewerId, String reviewerName,
            LocalDateTime reviewedAt) {
    }

    record ContentStatusRow(Long chapterId, String chapterTitle, Integer chapterSort, Long subjectId, String subjectName,
            String schoolLevel, String grade, Long textbookId, String textbookName, Long packageId, Integer version,
            String completeness, String reviewStatus, Integer materialCount, Integer checkCount, Integer basicCount,
            Integer advancedCount, String aiStatus, Long currentPackageId, boolean schedulable,
            LocalDateTime updatedAt) {
    }

    @Select("SELECT LAST_INSERT_ID()")
    long lastInsertId();

    // ---------------------------------------------------------------- 과목

    String SUBJECT_SELECT = """
            SELECT s.SUBJECT_ID, s.NAME, s.SCHOOL_LEVEL, s.GRADE, s.SORT_ORDER, s.USE_YN,
                   (SELECT COUNT(*) FROM TEXTBOOK t WHERE t.SUBJECT_ID = s.SUBJECT_ID) AS TEXTBOOK_COUNT,
                   (SELECT COUNT(*) FROM CHAPTER c WHERE c.SUBJECT_ID = s.SUBJECT_ID) AS CHAPTER_COUNT
            FROM SUBJECT s
            """;

    @Select("""
            <script>
            """ + SUBJECT_SELECT + """
            <where>
              <if test="schoolLevel != null and schoolLevel != ''">AND s.SCHOOL_LEVEL = #{schoolLevel}</if>
              <if test="grade != null and grade != ''">AND s.GRADE = #{grade}</if>
              <if test="!includeInactive">AND s.USE_YN = 'Y'</if>
            </where>
            ORDER BY s.SCHOOL_LEVEL DESC, s.GRADE, s.SORT_ORDER, s.SUBJECT_ID
            </script>
            """)
    List<SubjectRow> findSubjects(@Param("schoolLevel") String schoolLevel, @Param("grade") String grade,
            @Param("includeInactive") boolean includeInactive);

    @Select(SUBJECT_SELECT + " WHERE s.SUBJECT_ID = #{id}")
    SubjectRow findSubject(long id);

    @Insert("""
            INSERT INTO SUBJECT (NAME, SCHOOL_LEVEL, GRADE, SORT_ORDER, CREATED_BY)
            VALUES (#{name}, #{schoolLevel}, #{grade}, #{sortOrder}, #{actorId})
            """)
    void insertSubject(@Param("name") String name, @Param("schoolLevel") String schoolLevel, @Param("grade") String grade,
            @Param("sortOrder") int sortOrder, @Param("actorId") long actorId);

    @Update("""
            UPDATE SUBJECT SET NAME = #{name}, SCHOOL_LEVEL = #{schoolLevel}, GRADE = #{grade}, SORT_ORDER = #{sortOrder},
                   USE_YN = #{useYn}, UPDATED_BY = #{actorId}
            WHERE SUBJECT_ID = #{id}
            """)
    int updateSubject(@Param("id") long id, @Param("name") String name, @Param("schoolLevel") String schoolLevel,
            @Param("grade") String grade, @Param("sortOrder") int sortOrder, @Param("useYn") String useYn,
            @Param("actorId") long actorId);

    // ---------------------------------------------------------------- 교과서

    @Select("""
            <script>
            SELECT TEXTBOOK_ID, SUBJECT_ID, PUBLISHER, NAME, SORT_ORDER, USE_YN FROM TEXTBOOK
            WHERE SUBJECT_ID = #{subjectId}
            <if test="!includeInactive">AND USE_YN = 'Y'</if>
            ORDER BY SORT_ORDER, TEXTBOOK_ID
            </script>
            """)
    List<TextbookRow> findTextbooks(@Param("subjectId") long subjectId, @Param("includeInactive") boolean includeInactive);

    @Select("SELECT TEXTBOOK_ID, SUBJECT_ID, PUBLISHER, NAME, SORT_ORDER, USE_YN FROM TEXTBOOK WHERE TEXTBOOK_ID = #{id}")
    TextbookRow findTextbook(long id);

    @Insert("""
            INSERT INTO TEXTBOOK (SUBJECT_ID, PUBLISHER, NAME, SORT_ORDER, CREATED_BY)
            VALUES (#{subjectId}, #{publisher}, #{name}, #{sortOrder}, #{actorId})
            """)
    void insertTextbook(@Param("subjectId") long subjectId, @Param("publisher") String publisher,
            @Param("name") String name, @Param("sortOrder") int sortOrder, @Param("actorId") long actorId);

    @Update("""
            UPDATE TEXTBOOK SET PUBLISHER = #{publisher}, NAME = #{name}, SORT_ORDER = #{sortOrder}, USE_YN = #{useYn},
                   UPDATED_BY = #{actorId}
            WHERE TEXTBOOK_ID = #{id}
            """)
    int updateTextbook(@Param("id") long id, @Param("publisher") String publisher, @Param("name") String name,
            @Param("sortOrder") int sortOrder, @Param("useYn") String useYn, @Param("actorId") long actorId);

    // ---------------------------------------------------------------- 챕터

    String CHAPTER_SELECT = """
            SELECT c.CHAPTER_ID, c.SUBJECT_ID, s.NAME AS SUBJECT_NAME, s.SCHOOL_LEVEL, s.GRADE, c.TEXTBOOK_ID,
                   t.NAME AS TEXTBOOK_NAME, c.TITLE, c.DESCRIPTION, c.SORT_ORDER, c.USE_YN, c.CURRICULUM_VERSION,
                   c.ACHIEVEMENT_CODE
            FROM CHAPTER c JOIN SUBJECT s ON s.SUBJECT_ID = c.SUBJECT_ID LEFT JOIN TEXTBOOK t ON t.TEXTBOOK_ID = c.TEXTBOOK_ID
            """;

    /** scope: ALL(과목 전체), COMMON(공통 챕터), TEXTBOOK(해당 교과서) */
    @Select("""
            <script>
            """ + CHAPTER_SELECT + """
            WHERE c.SUBJECT_ID = #{subjectId}
            <if test="scope == 'COMMON'">AND c.TEXTBOOK_ID IS NULL</if>
            <if test="scope == 'TEXTBOOK'">AND c.TEXTBOOK_ID = #{textbookId}</if>
            <if test="!includeInactive">AND c.USE_YN = 'Y'</if>
            ORDER BY c.TEXTBOOK_ID IS NULL DESC, c.TEXTBOOK_ID, c.SORT_ORDER, c.CHAPTER_ID
            </script>
            """)
    List<ChapterRow> findChapters(@Param("subjectId") long subjectId, @Param("scope") String scope,
            @Param("textbookId") Long textbookId, @Param("includeInactive") boolean includeInactive);

    @Select(CHAPTER_SELECT + " WHERE c.CHAPTER_ID = #{id}")
    ChapterRow findChapter(long id);

    @Select("""
            <script>
            SELECT COALESCE(MAX(SORT_ORDER), 0) FROM CHAPTER WHERE SUBJECT_ID = #{subjectId}
            <choose><when test="textbookId == null">AND TEXTBOOK_ID IS NULL</when><otherwise>AND TEXTBOOK_ID = #{textbookId}</otherwise></choose>
            </script>
            """)
    int maxChapterSort(@Param("subjectId") long subjectId, @Param("textbookId") Long textbookId);

    @Insert("""
            INSERT INTO CHAPTER (SUBJECT_ID, TEXTBOOK_ID, TITLE, DESCRIPTION, SORT_ORDER, CURRICULUM_VERSION, ACHIEVEMENT_CODE, CREATED_BY)
            VALUES (#{subjectId}, #{textbookId}, #{title}, #{description}, #{sortOrder}, #{curriculumVersion}, #{achievementCode}, #{actorId})
            """)
    void insertChapter(@Param("subjectId") long subjectId, @Param("textbookId") Long textbookId,
            @Param("title") String title, @Param("description") String description, @Param("sortOrder") int sortOrder,
            @Param("curriculumVersion") String curriculumVersion, @Param("achievementCode") String achievementCode,
            @Param("actorId") long actorId);

    @Update("""
            UPDATE CHAPTER SET TITLE = #{title}, DESCRIPTION = #{description}, USE_YN = #{useYn},
                   CURRICULUM_VERSION = #{curriculumVersion}, ACHIEVEMENT_CODE = #{achievementCode}, UPDATED_BY = #{actorId}
            WHERE CHAPTER_ID = #{id}
            """)
    int updateChapter(@Param("id") long id, @Param("title") String title, @Param("description") String description,
            @Param("useYn") String useYn, @Param("curriculumVersion") String curriculumVersion,
            @Param("achievementCode") String achievementCode, @Param("actorId") long actorId);

    @Update("UPDATE CHAPTER SET SORT_ORDER = #{sortOrder}, UPDATED_BY = #{actorId} WHERE CHAPTER_ID = #{id}")
    void updateChapterSort(@Param("id") long id, @Param("sortOrder") int sortOrder, @Param("actorId") long actorId);

    // ---------------------------------------------------------------- 콘텐츠 묶음

    String PACKAGE_COLUMNS = """
            PACKAGE_ID, CHAPTER_ID, VERSION, SOURCE_TYPE, COMPLETENESS, MISSING_ITEMS, REVIEW_STATUS, APPROVED_BY,
            APPROVED_AT, IS_CURRENT_APPROVED, CREATED_AT, UPDATED_AT
            """;

    @Select("SELECT " + PACKAGE_COLUMNS + " FROM CONTENT_PACKAGE WHERE PACKAGE_ID = #{id}")
    PackageRow findPackage(long id);

    @Select("SELECT " + PACKAGE_COLUMNS + " FROM CONTENT_PACKAGE WHERE PACKAGE_ID = #{id} FOR UPDATE")
    PackageRow lockPackage(long id);

    @Select("""
            SELECT p.PACKAGE_ID, p.CHAPTER_ID, p.VERSION, p.SOURCE_TYPE, p.COMPLETENESS, p.REVIEW_STATUS,
                   p.IS_CURRENT_APPROVED, p.APPROVED_AT, p.CREATED_AT,
                   (SELECT COUNT(*) FROM MATERIAL m WHERE m.PACKAGE_ID = p.PACKAGE_ID) AS MATERIAL_COUNT,
                   (SELECT COUNT(*) FROM QUESTION q WHERE q.PACKAGE_ID = p.PACKAGE_ID AND q.QUESTION_SET = 'CHECK') AS CHECK_COUNT,
                   (SELECT COUNT(*) FROM QUESTION q WHERE q.PACKAGE_ID = p.PACKAGE_ID AND q.QUESTION_SET = 'BASIC') AS BASIC_COUNT,
                   (SELECT COUNT(*) FROM QUESTION q WHERE q.PACKAGE_ID = p.PACKAGE_ID AND q.QUESTION_SET = 'ADVANCED') AS ADVANCED_COUNT
            FROM CONTENT_PACKAGE p WHERE p.CHAPTER_ID = #{chapterId} ORDER BY p.VERSION DESC
            """)
    List<PackageSummaryRow> findPackageSummaries(long chapterId);

    @Select("SELECT COALESCE(MAX(VERSION), 0) FROM CONTENT_PACKAGE WHERE CHAPTER_ID = #{chapterId}")
    int maxVersion(long chapterId);

    @Select("""
            SELECT COUNT(*) FROM CONTENT_PACKAGE
            WHERE CHAPTER_ID = #{chapterId} AND REVIEW_STATUS IN ('DRAFT', 'REJECTED', 'REVIEW_PENDING')
            """)
    int countOpenPackages(long chapterId);

    /** 챕터의 현재 제공 버전(승인, 사용 중지 아님) */
    @Select("SELECT " + PACKAGE_COLUMNS + """
             FROM CONTENT_PACKAGE
            WHERE CHAPTER_ID = #{chapterId} AND IS_CURRENT_APPROVED = 1 AND REVIEW_STATUS = 'APPROVED'
              AND COMPLETENESS = 'COMPLETE'
            """)
    PackageRow findServingPackage(long chapterId);

    @Insert("""
            INSERT INTO CONTENT_PACKAGE (CHAPTER_ID, VERSION, SOURCE_TYPE, CREATED_BY)
            VALUES (#{chapterId}, #{version}, #{sourceType}, #{actorId})
            """)
    void insertPackage(@Param("chapterId") long chapterId, @Param("version") int version,
            @Param("sourceType") String sourceType, @Param("actorId") long actorId);

    @Update("""
            UPDATE CONTENT_PACKAGE SET COMPLETENESS = #{completeness}, MISSING_ITEMS = #{missingItems}
            WHERE PACKAGE_ID = #{id}
            """)
    void updateCompleteness(@Param("id") long id, @Param("completeness") String completeness,
            @Param("missingItems") String missingItems);

    @Update("UPDATE CONTENT_PACKAGE SET REVIEW_STATUS = #{status}, UPDATED_BY = #{actorId} WHERE PACKAGE_ID = #{id}")
    void updateReviewStatus(@Param("id") long id, @Param("status") String status, @Param("actorId") long actorId);

    @Update("UPDATE CONTENT_PACKAGE SET IS_CURRENT_APPROVED = 0 WHERE CHAPTER_ID = #{chapterId} AND PACKAGE_ID <> #{keepId}")
    void clearCurrentApproved(@Param("chapterId") long chapterId, @Param("keepId") long keepId);

    @Update("""
            UPDATE CONTENT_PACKAGE SET REVIEW_STATUS = 'APPROVED', APPROVED_BY = #{actorId}, APPROVED_AT = NOW(),
                   IS_CURRENT_APPROVED = 1, UPDATED_BY = #{actorId}
            WHERE PACKAGE_ID = #{id}
            """)
    void approve(@Param("id") long id, @Param("actorId") long actorId);

    @Update("UPDATE CONTENT_PACKAGE SET UPDATED_AT = NOW(), UPDATED_BY = #{actorId} WHERE PACKAGE_ID = #{id}")
    void touchPackage(@Param("id") long id, @Param("actorId") long actorId);

    // ---------------------------------------------------------------- 학습자료

    @Select("""
            SELECT MATERIAL_ID, PACKAGE_ID, TITLE, BODY_MD, SOURCE, SORT_ORDER FROM MATERIAL
            WHERE PACKAGE_ID = #{packageId} ORDER BY SORT_ORDER, MATERIAL_ID
            """)
    List<MaterialRow> findMaterials(long packageId);

    @Select("SELECT MATERIAL_ID, PACKAGE_ID, TITLE, BODY_MD, SOURCE, SORT_ORDER FROM MATERIAL WHERE MATERIAL_ID = #{id}")
    MaterialRow findMaterial(long id);

    @Insert("""
            INSERT INTO MATERIAL (PACKAGE_ID, TITLE, BODY_MD, SOURCE, SORT_ORDER, CREATED_BY)
            VALUES (#{packageId}, #{title}, #{bodyMd}, #{source}, #{sortOrder}, #{actorId})
            """)
    void insertMaterial(@Param("packageId") long packageId, @Param("title") String title, @Param("bodyMd") String bodyMd,
            @Param("source") String source, @Param("sortOrder") int sortOrder, @Param("actorId") long actorId);

    @Update("""
            UPDATE MATERIAL SET TITLE = #{title}, BODY_MD = #{bodyMd}, SOURCE = #{source}, SORT_ORDER = #{sortOrder},
                   UPDATED_BY = #{actorId}
            WHERE MATERIAL_ID = #{id}
            """)
    void updateMaterial(@Param("id") long id, @Param("title") String title, @Param("bodyMd") String bodyMd,
            @Param("source") String source, @Param("sortOrder") int sortOrder, @Param("actorId") long actorId);

    @Delete("DELETE FROM MATERIAL WHERE MATERIAL_ID = #{id}")
    void deleteMaterial(long id);

    @Select("SELECT COALESCE(MAX(SORT_ORDER), 0) FROM MATERIAL WHERE PACKAGE_ID = #{packageId}")
    int maxMaterialSort(long packageId);

    // ---------------------------------------------------------------- 문항·선택지

    String QUESTION_COLUMNS = """
            QUESTION_ID, PACKAGE_ID, QUESTION_SET, QUESTION_TYPE, BODY_MD, ANSWER_TEXT, EXPLANATION_MD, DIFFICULTY,
            SOURCE, SORT_ORDER
            """;

    @Select("SELECT " + QUESTION_COLUMNS + " FROM QUESTION WHERE PACKAGE_ID = #{packageId} ORDER BY QUESTION_SET, SORT_ORDER, QUESTION_ID")
    List<QuestionRow> findQuestions(long packageId);

    @Select("""
            SELECT """ + " " + QUESTION_COLUMNS + """
             FROM QUESTION WHERE PACKAGE_ID = #{packageId} AND QUESTION_SET = #{set} ORDER BY SORT_ORDER, QUESTION_ID
            """)
    List<QuestionRow> findQuestionsBySet(@Param("packageId") long packageId, @Param("set") String set);

    @Select("SELECT " + QUESTION_COLUMNS + " FROM QUESTION WHERE QUESTION_ID = #{id}")
    QuestionRow findQuestion(long id);

    @Insert("""
            INSERT INTO QUESTION (PACKAGE_ID, QUESTION_SET, QUESTION_TYPE, BODY_MD, ANSWER_TEXT, EXPLANATION_MD, DIFFICULTY,
                                  SOURCE, SORT_ORDER, CREATED_BY)
            VALUES (#{packageId}, #{questionSet}, #{questionType}, #{bodyMd}, #{answerText}, #{explanationMd}, #{difficulty},
                    #{source}, #{sortOrder}, #{actorId})
            """)
    void insertQuestion(@Param("packageId") long packageId, @Param("questionSet") String questionSet,
            @Param("questionType") String questionType, @Param("bodyMd") String bodyMd,
            @Param("answerText") String answerText, @Param("explanationMd") String explanationMd,
            @Param("difficulty") Integer difficulty, @Param("source") String source, @Param("sortOrder") int sortOrder,
            @Param("actorId") long actorId);

    @Update("""
            UPDATE QUESTION SET QUESTION_SET = #{questionSet}, QUESTION_TYPE = #{questionType}, BODY_MD = #{bodyMd},
                   ANSWER_TEXT = #{answerText}, EXPLANATION_MD = #{explanationMd}, DIFFICULTY = #{difficulty},
                   SOURCE = #{source}, SORT_ORDER = #{sortOrder}, UPDATED_BY = #{actorId}
            WHERE QUESTION_ID = #{id}
            """)
    void updateQuestion(@Param("id") long id, @Param("questionSet") String questionSet,
            @Param("questionType") String questionType, @Param("bodyMd") String bodyMd,
            @Param("answerText") String answerText, @Param("explanationMd") String explanationMd,
            @Param("difficulty") Integer difficulty, @Param("source") String source, @Param("sortOrder") int sortOrder,
            @Param("actorId") long actorId);

    @Delete("DELETE FROM QUESTION WHERE QUESTION_ID = #{id}")
    void deleteQuestion(long id);

    @Select("SELECT COALESCE(MAX(SORT_ORDER), 0) FROM QUESTION WHERE PACKAGE_ID = #{packageId} AND QUESTION_SET = #{set}")
    int maxQuestionSort(@Param("packageId") long packageId, @Param("set") String set);

    @Select("""
            SELECT c.CHOICE_ID, c.QUESTION_ID, c.LABEL, c.BODY_MD, c.IS_CORRECT, c.SORT_ORDER
            FROM QUESTION_CHOICE c JOIN QUESTION q ON q.QUESTION_ID = c.QUESTION_ID
            WHERE q.PACKAGE_ID = #{packageId} ORDER BY c.QUESTION_ID, c.SORT_ORDER, c.CHOICE_ID
            """)
    List<ChoiceRow> findChoicesByPackage(long packageId);

    @Select("""
            SELECT CHOICE_ID, QUESTION_ID, LABEL, BODY_MD, IS_CORRECT, SORT_ORDER FROM QUESTION_CHOICE
            WHERE QUESTION_ID = #{questionId} ORDER BY SORT_ORDER, CHOICE_ID
            """)
    List<ChoiceRow> findChoices(long questionId);

    @Insert("""
            INSERT INTO QUESTION_CHOICE (QUESTION_ID, LABEL, BODY_MD, IS_CORRECT, SORT_ORDER, CREATED_BY)
            VALUES (#{questionId}, #{label}, #{bodyMd}, #{correct}, #{sortOrder}, #{actorId})
            """)
    void insertChoice(@Param("questionId") long questionId, @Param("label") String label, @Param("bodyMd") String bodyMd,
            @Param("correct") boolean correct, @Param("sortOrder") int sortOrder, @Param("actorId") long actorId);

    @Delete("DELETE FROM QUESTION_CHOICE WHERE QUESTION_ID = #{questionId}")
    void deleteChoices(long questionId);

    /** 풀이 기록이 참조하는 선택지·문항은 지울 수 없다(제출 당시 버전 보존). */
    @Select("SELECT COUNT(*) FROM ATTEMPT_ANSWER WHERE QUESTION_ID = #{questionId}")
    int countAnswersForQuestion(long questionId);

    // ---------------------------------------------------------------- 첨부

    @Select("""
            <script>
            SELECT ATTACHMENT_ID, OWNER_TYPE, OWNER_ID, FILE_PATH, MIME_TYPE, SIZE, ALT_TEXT FROM ATTACHMENT
            WHERE OWNER_TYPE = #{ownerType} AND OWNER_ID IN
            <foreach collection="ownerIds" item="id" open="(" separator="," close=")">#{id}</foreach>
            ORDER BY ATTACHMENT_ID
            </script>
            """)
    List<AttachmentRow> findAttachments(@Param("ownerType") String ownerType, @Param("ownerIds") List<Long> ownerIds);

    @Insert("""
            INSERT INTO ATTACHMENT (OWNER_TYPE, OWNER_ID, FILE_PATH, MIME_TYPE, SIZE, ALT_TEXT, CREATED_BY)
            VALUES (#{ownerType}, #{ownerId}, #{filePath}, #{mimeType}, #{size}, #{altText}, #{actorId})
            """)
    void insertAttachment(@Param("ownerType") String ownerType, @Param("ownerId") long ownerId,
            @Param("filePath") String filePath, @Param("mimeType") String mimeType, @Param("size") int size,
            @Param("altText") String altText, @Param("actorId") long actorId);

    @Delete("DELETE FROM ATTACHMENT WHERE OWNER_TYPE = #{ownerType} AND OWNER_ID = #{ownerId}")
    void deleteAttachments(@Param("ownerType") String ownerType, @Param("ownerId") long ownerId);

    // ---------------------------------------------------------------- 검수 이력

    @Insert("""
            INSERT INTO CONTENT_REVIEW (PACKAGE_ID, ACTION, COMMENT, REVIEWER_ID, REVIEWED_AT, CREATED_BY)
            VALUES (#{packageId}, #{action}, #{comment}, #{actorId}, NOW(), #{actorId})
            """)
    void insertReview(@Param("packageId") long packageId, @Param("action") String action,
            @Param("comment") String comment, @Param("actorId") long actorId);

    @Select("""
            SELECT r.REVIEW_ID, r.PACKAGE_ID, r.ACTION, r.COMMENT, r.REVIEWER_ID, u.NAME AS REVIEWER_NAME, r.REVIEWED_AT
            FROM CONTENT_REVIEW r JOIN `USER` u ON u.USER_ID = r.REVIEWER_ID
            WHERE r.PACKAGE_ID = #{packageId} ORDER BY r.REVIEW_ID DESC
            """)
    List<ReviewRow> findReviews(long packageId);

    // ---------------------------------------------------------------- AD-01 학습 정보 목록

    String CONTENT_STATUS_FROM = """
            FROM CHAPTER c
            JOIN SUBJECT s ON s.SUBJECT_ID = c.SUBJECT_ID
            LEFT JOIN TEXTBOOK t ON t.TEXTBOOK_ID = c.TEXTBOOK_ID
            LEFT JOIN CONTENT_PACKAGE p ON p.PACKAGE_ID = (
                SELECT p2.PACKAGE_ID FROM CONTENT_PACKAGE p2 WHERE p2.CHAPTER_ID = c.CHAPTER_ID ORDER BY p2.VERSION DESC LIMIT 1)
            LEFT JOIN CONTENT_PACKAGE cur ON cur.CHAPTER_ID = c.CHAPTER_ID AND cur.IS_CURRENT_APPROVED = 1
            LEFT JOIN AI_GENERATION_JOB j ON j.JOB_ID = (
                SELECT j2.JOB_ID FROM AI_GENERATION_JOB j2 WHERE j2.CHAPTER_ID = c.CHAPTER_ID ORDER BY j2.JOB_ID DESC LIMIT 1)
            """;

    String CONTENT_STATUS_WHERE = """
            <where>
              c.USE_YN = 'Y'
              <if test="schoolLevel != null and schoolLevel != ''">AND s.SCHOOL_LEVEL = #{schoolLevel}</if>
              <if test="grade != null and grade != ''">AND s.GRADE = #{grade}</if>
              <if test="subjectId != null">AND c.SUBJECT_ID = #{subjectId}</if>
              <if test="textbookId != null">AND (c.TEXTBOOK_ID = #{textbookId} OR c.TEXTBOOK_ID IS NULL)</if>
              <if test="keyword != null and keyword != ''">AND c.TITLE LIKE CONCAT('%', #{keyword}, '%')</if>
              <if test="status == 'NONE'">AND p.PACKAGE_ID IS NULL</if>
              <if test="status == 'GENERATING'">AND j.STATUS IN ('QUEUED', 'GENERATING')</if>
              <if test="status == 'INCOMPLETE'">AND p.COMPLETENESS = 'INCOMPLETE' AND p.REVIEW_STATUS IN ('DRAFT', 'REJECTED')</if>
              <if test="status == 'DRAFT' or status == 'REVIEW_PENDING' or status == 'REJECTED' or status == 'APPROVED' or status == 'SUSPENDED'">
                AND p.REVIEW_STATUS = #{status}
              </if>
              <if test="status == 'SCHEDULABLE'">AND cur.REVIEW_STATUS = 'APPROVED' AND cur.COMPLETENESS = 'COMPLETE'</if>
            </where>
            """;

    @Select("""
            <script>
            SELECT c.CHAPTER_ID, c.TITLE AS CHAPTER_TITLE, c.SORT_ORDER AS CHAPTER_SORT, s.SUBJECT_ID, s.NAME AS SUBJECT_NAME,
                   s.SCHOOL_LEVEL, s.GRADE, c.TEXTBOOK_ID, t.NAME AS TEXTBOOK_NAME, p.PACKAGE_ID, p.VERSION,
                   p.COMPLETENESS, p.REVIEW_STATUS,
                   (SELECT COUNT(*) FROM MATERIAL m WHERE m.PACKAGE_ID = p.PACKAGE_ID) AS MATERIAL_COUNT,
                   (SELECT COUNT(*) FROM QUESTION q WHERE q.PACKAGE_ID = p.PACKAGE_ID AND q.QUESTION_SET = 'CHECK') AS CHECK_COUNT,
                   (SELECT COUNT(*) FROM QUESTION q WHERE q.PACKAGE_ID = p.PACKAGE_ID AND q.QUESTION_SET = 'BASIC') AS BASIC_COUNT,
                   (SELECT COUNT(*) FROM QUESTION q WHERE q.PACKAGE_ID = p.PACKAGE_ID AND q.QUESTION_SET = 'ADVANCED') AS ADVANCED_COUNT,
                   j.STATUS AS AI_STATUS, cur.PACKAGE_ID AS CURRENT_PACKAGE_ID,
                   (cur.REVIEW_STATUS = 'APPROVED' AND cur.COMPLETENESS = 'COMPLETE') IS TRUE AS SCHEDULABLE,
                   COALESCE(p.UPDATED_AT, c.UPDATED_AT) AS UPDATED_AT
            """ + CONTENT_STATUS_FROM + CONTENT_STATUS_WHERE + """
            ORDER BY s.GRADE, s.SORT_ORDER, c.TEXTBOOK_ID IS NULL DESC, c.TEXTBOOK_ID, c.SORT_ORDER, c.CHAPTER_ID
            LIMIT #{limit} OFFSET #{offset}
            </script>
            """)
    List<ContentStatusRow> findContentStatus(@Param("schoolLevel") String schoolLevel, @Param("grade") String grade,
            @Param("subjectId") Long subjectId, @Param("textbookId") Long textbookId, @Param("keyword") String keyword,
            @Param("status") String status, @Param("limit") int limit, @Param("offset") int offset);

    @Select("<script>SELECT COUNT(*) " + CONTENT_STATUS_FROM + CONTENT_STATUS_WHERE + "</script>")
    long countContentStatus(@Param("schoolLevel") String schoolLevel, @Param("grade") String grade,
            @Param("subjectId") Long subjectId, @Param("textbookId") Long textbookId, @Param("keyword") String keyword,
            @Param("status") String status);
}
