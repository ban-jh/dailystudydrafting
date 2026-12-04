package com.dailystudy.api.admin.system;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** 설정 이력, 공지, 사용자 관리 조회. */
@Mapper
public interface SystemMapper {

    record SettingHistoryRow(Long historyId, String settingKey, String beforeValue, String afterValue, Long changedBy,
            String changedByName, LocalDateTime changedAt) {
    }

    record NoticeRow(Long noticeId, String title, String body, String status, LocalDateTime startAt,
            LocalDateTime endAt, LocalDateTime createdAt, LocalDateTime updatedAt) {
    }

    record UserListRow(Long userId, String email, String name, String role, String status, String grade,
            String schoolName, LocalDateTime lastLoginAt, LocalDateTime createdAt) {
    }

    record CourseRow(Long subjectId, String subjectName, Long textbookId, String textbookName) {
    }

    record LinkRow(Long linkId, Long studentId, String studentName, Long parentId, String parentName, String status,
            LocalDateTime consentGivenAt, LocalDateTime linkedAt, LocalDateTime createdAt) {
    }

    record StudentProfileRow(LocalDate birthDate, String schoolName, String schoolLevel, String grade) {
    }

    @Select("SELECT LAST_INSERT_ID()")
    long lastInsertId();

    // ---------------------------------------------------------------- 설정 이력

    @Select("""
            <script>
            SELECT h.HISTORY_ID, h.SETTING_KEY, h.BEFORE_VALUE, h.AFTER_VALUE, h.CHANGED_BY, u.NAME AS CHANGED_BY_NAME, h.CHANGED_AT
            FROM SETTING_HISTORY h JOIN `USER` u ON u.USER_ID = h.CHANGED_BY
            <where><if test="key != null and key != ''">h.SETTING_KEY = #{key}</if></where>
            ORDER BY h.HISTORY_ID DESC LIMIT #{limit} OFFSET #{offset}
            </script>
            """)
    List<SettingHistoryRow> findSettingHistory(@Param("key") String key, @Param("limit") int limit, @Param("offset") int offset);

    @Select("""
            <script>
            SELECT COUNT(*) FROM SETTING_HISTORY h
            <where><if test="key != null and key != ''">h.SETTING_KEY = #{key}</if></where>
            </script>
            """)
    long countSettingHistory(@Param("key") String key);

    @Select("""
            SELECT PACKAGE_ID FROM CONTENT_PACKAGE WHERE REVIEW_STATUS IN ('DRAFT', 'REJECTED', 'REVIEW_PENDING')
            """)
    List<Long> findOpenPackageIds();

    // ---------------------------------------------------------------- 공지

    String NOTICE_COLUMNS = "NOTICE_ID, TITLE, BODY, STATUS, START_AT, END_AT, CREATED_AT, UPDATED_AT";

    @Select("""
            <script>
            SELECT """ + " " + NOTICE_COLUMNS + """
             FROM NOTICE
            <where><if test="status != null and status != ''">STATUS = #{status}</if></where>
            ORDER BY NOTICE_ID DESC LIMIT #{limit} OFFSET #{offset}
            </script>
            """)
    List<NoticeRow> findNotices(@Param("status") String status, @Param("limit") int limit, @Param("offset") int offset);

    @Select("""
            <script>
            SELECT COUNT(*) FROM NOTICE <where><if test="status != null and status != ''">STATUS = #{status}</if></where>
            </script>
            """)
    long countNotices(@Param("status") String status);

    @Select("SELECT " + NOTICE_COLUMNS + " FROM NOTICE WHERE NOTICE_ID = #{id}")
    NoticeRow findNotice(long id);

    @Insert("""
            INSERT INTO NOTICE (TITLE, BODY, STATUS, START_AT, END_AT, CREATED_BY)
            VALUES (#{title}, #{body}, #{status}, #{startAt}, #{endAt}, #{actorId})
            """)
    void insertNotice(@Param("title") String title, @Param("body") String body, @Param("status") String status,
            @Param("startAt") LocalDateTime startAt, @Param("endAt") LocalDateTime endAt, @Param("actorId") long actorId);

    @Update("""
            UPDATE NOTICE SET TITLE = #{title}, BODY = #{body}, STATUS = #{status}, START_AT = #{startAt}, END_AT = #{endAt},
                   UPDATED_BY = #{actorId}
            WHERE NOTICE_ID = #{id}
            """)
    void updateNotice(@Param("id") long id, @Param("title") String title, @Param("body") String body,
            @Param("status") String status, @Param("startAt") LocalDateTime startAt, @Param("endAt") LocalDateTime endAt,
            @Param("actorId") long actorId);

    // ---------------------------------------------------------------- 사용자

    String USER_WHERE = """
            <where>
              <if test="keyword != null and keyword != ''">AND (u.NAME LIKE CONCAT('%', #{keyword}, '%') OR u.EMAIL LIKE CONCAT('%', #{keyword}, '%'))</if>
              <if test="role != null and role != ''">AND u.ROLE = #{role}</if>
              <if test="status != null and status != ''">AND u.STATUS = #{status}</if>
            </where>
            """;

    @Select("""
            <script>
            SELECT u.USER_ID, u.EMAIL, u.NAME, u.ROLE, u.STATUS, sp.GRADE, sp.SCHOOL_NAME, u.LAST_LOGIN_AT, u.CREATED_AT
            FROM `USER` u LEFT JOIN STUDENT_PROFILE sp ON sp.USER_ID = u.USER_ID
            """ + USER_WHERE + """
            ORDER BY u.USER_ID DESC LIMIT #{limit} OFFSET #{offset}
            </script>
            """)
    List<UserListRow> findUsers(@Param("keyword") String keyword, @Param("role") String role, @Param("status") String status,
            @Param("limit") int limit, @Param("offset") int offset);

    @Select("<script>SELECT COUNT(*) FROM `USER` u " + USER_WHERE + "</script>")
    long countUsers(@Param("keyword") String keyword, @Param("role") String role, @Param("status") String status);

    @Select("SELECT BIRTH_DATE, SCHOOL_NAME, SCHOOL_LEVEL, GRADE FROM STUDENT_PROFILE WHERE USER_ID = #{userId}")
    StudentProfileRow findStudentProfile(long userId);

    @Select("""
            SELECT sc.SUBJECT_ID, s.NAME AS SUBJECT_NAME, sc.TEXTBOOK_ID, t.NAME AS TEXTBOOK_NAME
            FROM STUDENT_COURSE sc JOIN SUBJECT s ON s.SUBJECT_ID = sc.SUBJECT_ID
            LEFT JOIN TEXTBOOK t ON t.TEXTBOOK_ID = sc.TEXTBOOK_ID
            WHERE sc.STUDENT_ID = #{studentId} ORDER BY s.SORT_ORDER, s.SUBJECT_ID
            """)
    List<CourseRow> findCourses(long studentId);

    @Select("""
            SELECT g.LINK_ID, g.STUDENT_ID, su.NAME AS STUDENT_NAME, g.PARENT_ID, pu.NAME AS PARENT_NAME, g.STATUS,
                   g.CONSENT_GIVEN_AT, g.LINKED_AT, g.CREATED_AT
            FROM GUARDIAN_LINK g JOIN `USER` su ON su.USER_ID = g.STUDENT_ID JOIN `USER` pu ON pu.USER_ID = g.PARENT_ID
            WHERE (g.STUDENT_ID = #{userId} OR g.PARENT_ID = #{userId}) AND g.STATUS IN ('PENDING', 'LINKED')
            ORDER BY g.LINK_ID
            """)
    List<LinkRow> findLinks(long userId);
}
