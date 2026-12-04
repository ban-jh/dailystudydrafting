package com.dailystudy.api.admin.schedule;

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

/** 일일 스케줄(SCHEDULE_DAY·SCHEDULE_ITEM)과 공휴일(HOLIDAY). */
@Mapper
public interface ScheduleMapper {

    record DayRow(Long scheduleDayId, LocalDate studyDate, String schoolLevel, String grade, String status,
            LocalTime publishTime, LocalDateTime publishedAt, Integer itemCount) {
    }

    record ItemRow(Long scheduleItemId, Long scheduleDayId, Long chapterId, String chapterTitle, Long subjectId,
            String subjectName, Long textbookId, String textbookName, Long packageId, Integer version,
            Integer sortOrder, Long servingPackageId) {
    }

    record HolidayRow(Long holidayId, LocalDate holidayDate, String name, String holidayType, String applyYn) {
    }

    /** 스케줄에 넣을 수 있는 챕터(현재 제공 버전이 승인·필수 구성 완료) */
    record SchedulableRow(Long chapterId, String chapterTitle, Integer chapterSort, Long subjectId, String subjectName,
            String grade, Long textbookId, String textbookName, Long packageId, Integer version,
            LocalDateTime approvedAt, Integer checkCount, Integer basicCount, Integer advancedCount) {
    }

    @Select("SELECT LAST_INSERT_ID()")
    long lastInsertId();

    String DAY_SELECT = """
            SELECT d.SCHEDULE_DAY_ID, d.STUDY_DATE, d.SCHOOL_LEVEL, d.GRADE, d.STATUS, d.PUBLISH_TIME, d.PUBLISHED_AT,
                   (SELECT COUNT(*) FROM SCHEDULE_ITEM i WHERE i.SCHEDULE_DAY_ID = d.SCHEDULE_DAY_ID) AS ITEM_COUNT
            FROM SCHEDULE_DAY d
            """;

    @Select(DAY_SELECT + """
            WHERE d.GRADE = #{grade} AND d.STUDY_DATE BETWEEN #{from} AND #{to}
            ORDER BY d.STUDY_DATE
            """)
    List<DayRow> findDays(@Param("grade") String grade, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Select(DAY_SELECT + " WHERE d.STUDY_DATE = #{date} AND d.GRADE = #{grade}")
    DayRow findDay(@Param("date") LocalDate date, @Param("grade") String grade);

    @Select(DAY_SELECT + " WHERE d.SCHEDULE_DAY_ID = #{id}")
    DayRow findDayById(long id);

    @Select("SELECT SCHEDULE_DAY_ID FROM SCHEDULE_DAY WHERE SCHEDULE_DAY_ID = #{id} FOR UPDATE")
    Long lockDay(long id);

    @Insert("""
            INSERT INTO SCHEDULE_DAY (STUDY_DATE, SCHOOL_LEVEL, GRADE, STATUS, PUBLISH_TIME, CREATED_BY)
            VALUES (#{date}, #{schoolLevel}, #{grade}, 'DRAFT', #{publishTime}, #{actorId})
            """)
    void insertDay(@Param("date") LocalDate date, @Param("schoolLevel") String schoolLevel, @Param("grade") String grade,
            @Param("publishTime") LocalTime publishTime, @Param("actorId") long actorId);

    @Update("UPDATE SCHEDULE_DAY SET PUBLISH_TIME = #{publishTime}, UPDATED_BY = #{actorId} WHERE SCHEDULE_DAY_ID = #{id}")
    void updatePublishTime(@Param("id") long id, @Param("publishTime") LocalTime publishTime, @Param("actorId") long actorId);

    @Update("UPDATE SCHEDULE_DAY SET STATUS = #{status}, UPDATED_BY = #{actorId} WHERE SCHEDULE_DAY_ID = #{id}")
    void updateStatus(@Param("id") long id, @Param("status") String status, @Param("actorId") long actorId);

    @Update("""
            UPDATE SCHEDULE_DAY SET STATUS = 'PUBLISHED', PUBLISHED_BY = #{actorId}, PUBLISHED_AT = NOW(), UPDATED_BY = #{actorId}
            WHERE SCHEDULE_DAY_ID = #{id}
            """)
    void publish(@Param("id") long id, @Param("actorId") long actorId);

    @Select("""
            SELECT i.SCHEDULE_ITEM_ID, i.SCHEDULE_DAY_ID, i.CHAPTER_ID, c.TITLE AS CHAPTER_TITLE, c.SUBJECT_ID,
                   s.NAME AS SUBJECT_NAME, c.TEXTBOOK_ID, t.NAME AS TEXTBOOK_NAME, i.PACKAGE_ID, p.VERSION, i.SORT_ORDER,
                   (SELECT cur.PACKAGE_ID FROM CONTENT_PACKAGE cur
                     WHERE cur.CHAPTER_ID = i.CHAPTER_ID AND cur.IS_CURRENT_APPROVED = 1
                       AND cur.REVIEW_STATUS = 'APPROVED' AND cur.COMPLETENESS = 'COMPLETE') AS SERVING_PACKAGE_ID
            FROM SCHEDULE_ITEM i
            JOIN CHAPTER c ON c.CHAPTER_ID = i.CHAPTER_ID
            JOIN SUBJECT s ON s.SUBJECT_ID = c.SUBJECT_ID
            LEFT JOIN TEXTBOOK t ON t.TEXTBOOK_ID = c.TEXTBOOK_ID
            JOIN CONTENT_PACKAGE p ON p.PACKAGE_ID = i.PACKAGE_ID
            WHERE i.SCHEDULE_DAY_ID = #{dayId}
            ORDER BY i.SORT_ORDER, i.SCHEDULE_ITEM_ID
            """)
    List<ItemRow> findItems(long dayId);

    @Insert("""
            INSERT INTO SCHEDULE_ITEM (SCHEDULE_DAY_ID, PACKAGE_ID, CHAPTER_ID, SORT_ORDER, CREATED_BY)
            VALUES (#{dayId}, #{packageId}, #{chapterId}, #{sortOrder}, #{actorId})
            """)
    void insertItem(@Param("dayId") long dayId, @Param("packageId") long packageId, @Param("chapterId") long chapterId,
            @Param("sortOrder") int sortOrder, @Param("actorId") long actorId);

    @Update("UPDATE SCHEDULE_ITEM SET SORT_ORDER = #{sortOrder}, UPDATED_BY = #{actorId} WHERE SCHEDULE_ITEM_ID = #{id}")
    void updateItemSort(@Param("id") long id, @Param("sortOrder") int sortOrder, @Param("actorId") long actorId);

    @Select("SELECT COUNT(*) FROM QUIZ_ATTEMPT WHERE SCHEDULE_ITEM_ID = #{itemId}")
    int countAttemptsForItem(long itemId);

    @Delete("DELETE FROM SCHEDULE_OVERRIDE WHERE SCHEDULE_ITEM_ID = #{itemId}")
    void deleteOverridesForItem(long itemId);

    @Delete("DELETE FROM SCHEDULE_ITEM WHERE SCHEDULE_ITEM_ID = #{itemId}")
    void deleteItem(long itemId);

    String SCHEDULABLE_SELECT = """
            SELECT c.CHAPTER_ID, c.TITLE AS CHAPTER_TITLE, c.SORT_ORDER AS CHAPTER_SORT, s.SUBJECT_ID, s.NAME AS SUBJECT_NAME,
                   s.GRADE, c.TEXTBOOK_ID, t.NAME AS TEXTBOOK_NAME, p.PACKAGE_ID, p.VERSION, p.APPROVED_AT,
                   (SELECT COUNT(*) FROM QUESTION q WHERE q.PACKAGE_ID = p.PACKAGE_ID AND q.QUESTION_SET = 'CHECK') AS CHECK_COUNT,
                   (SELECT COUNT(*) FROM QUESTION q WHERE q.PACKAGE_ID = p.PACKAGE_ID AND q.QUESTION_SET = 'BASIC') AS BASIC_COUNT,
                   (SELECT COUNT(*) FROM QUESTION q WHERE q.PACKAGE_ID = p.PACKAGE_ID AND q.QUESTION_SET = 'ADVANCED') AS ADVANCED_COUNT
            FROM CHAPTER c
            JOIN SUBJECT s ON s.SUBJECT_ID = c.SUBJECT_ID
            LEFT JOIN TEXTBOOK t ON t.TEXTBOOK_ID = c.TEXTBOOK_ID
            JOIN CONTENT_PACKAGE p ON p.CHAPTER_ID = c.CHAPTER_ID AND p.IS_CURRENT_APPROVED = 1
                 AND p.REVIEW_STATUS = 'APPROVED' AND p.COMPLETENESS = 'COMPLETE'
            """;

    @Select("""
            <script>
            """ + SCHEDULABLE_SELECT + """
            WHERE c.USE_YN = 'Y' AND s.USE_YN = 'Y'
              <if test="grade != null and grade != ''">AND s.GRADE = #{grade}</if>
              <if test="subjectId != null">AND c.SUBJECT_ID = #{subjectId}</if>
              <if test="textbookId != null">AND (c.TEXTBOOK_ID = #{textbookId} OR c.TEXTBOOK_ID IS NULL)</if>
              <if test="keyword != null and keyword != ''">AND c.TITLE LIKE CONCAT('%', #{keyword}, '%')</if>
            ORDER BY s.SORT_ORDER, s.SUBJECT_ID, c.TEXTBOOK_ID IS NULL DESC, c.TEXTBOOK_ID, c.SORT_ORDER
            LIMIT 500
            </script>
            """)
    List<SchedulableRow> findSchedulable(@Param("grade") String grade, @Param("subjectId") Long subjectId,
            @Param("textbookId") Long textbookId, @Param("keyword") String keyword);

    @Select(SCHEDULABLE_SELECT + " WHERE c.CHAPTER_ID = #{chapterId} AND c.USE_YN = 'Y' AND s.USE_YN = 'Y'")
    SchedulableRow findSchedulableChapter(long chapterId);

    // ---------------------------------------------------------------- 공휴일

    String HOLIDAY_COLUMNS = "HOLIDAY_ID, HOLIDAY_DATE, NAME, HOLIDAY_TYPE, APPLY_YN";

    @Select("SELECT " + HOLIDAY_COLUMNS + " FROM HOLIDAY WHERE HOLIDAY_DATE BETWEEN #{from} AND #{to} ORDER BY HOLIDAY_DATE")
    List<HolidayRow> findHolidays(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Select("SELECT " + HOLIDAY_COLUMNS + " FROM HOLIDAY WHERE HOLIDAY_ID = #{id}")
    HolidayRow findHoliday(long id);

    @Select("SELECT " + HOLIDAY_COLUMNS + " FROM HOLIDAY WHERE HOLIDAY_DATE = #{date}")
    HolidayRow findHolidayByDate(LocalDate date);

    @Insert("""
            INSERT INTO HOLIDAY (HOLIDAY_DATE, NAME, HOLIDAY_TYPE, APPLY_YN, CREATED_BY)
            VALUES (#{date}, #{name}, #{type}, #{applyYn}, #{actorId})
            """)
    void insertHoliday(@Param("date") LocalDate date, @Param("name") String name, @Param("type") String type,
            @Param("applyYn") String applyYn, @Param("actorId") long actorId);

    @Update("""
            UPDATE HOLIDAY SET HOLIDAY_DATE = #{date}, NAME = #{name}, HOLIDAY_TYPE = #{type}, APPLY_YN = #{applyYn},
                   UPDATED_BY = #{actorId}
            WHERE HOLIDAY_ID = #{id}
            """)
    void updateHoliday(@Param("id") long id, @Param("date") LocalDate date, @Param("name") String name,
            @Param("type") String type, @Param("applyYn") String applyYn, @Param("actorId") long actorId);

    @Delete("DELETE FROM HOLIDAY WHERE HOLIDAY_ID = #{id}")
    void deleteHoliday(long id);
}
