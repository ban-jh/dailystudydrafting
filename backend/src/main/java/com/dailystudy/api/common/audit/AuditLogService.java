package com.dailystudy.api.common.audit;

import com.dailystudy.api.common.web.ClientIp;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

/**
 * 감사 로그(12_개발기준 6장): 관리자 로그인, 콘텐츠 승인·반려·사용 중지·재개, 스케줄 게시·취소,
 * 사용자 역할 변경·정지, 설정 변경, (2차) 코드·메뉴·권한 변경.
 */
@Service
public class AuditLogService {

    /** 감사 로그 동작 이름 */
    public static final class Actions {
        public static final String ADMIN_LOGIN = "ADMIN_LOGIN";
        public static final String CONTENT_APPROVE = "CONTENT_APPROVE";
        public static final String CONTENT_REJECT = "CONTENT_REJECT";
        public static final String CONTENT_SUSPEND = "CONTENT_SUSPEND";
        public static final String CONTENT_RESUME = "CONTENT_RESUME";
        public static final String SCHEDULE_PUBLISH = "SCHEDULE_PUBLISH";
        public static final String SCHEDULE_UPDATE = "SCHEDULE_UPDATE";
        public static final String SCHEDULE_CANCEL = "SCHEDULE_CANCEL";
        public static final String USER_STATUS_CHANGE = "USER_STATUS_CHANGE";
        public static final String USER_ROLE_CHANGE = "USER_ROLE_CHANGE";
        public static final String USER_PASSWORD_RESET = "USER_PASSWORD_RESET";
        public static final String SETTING_CHANGE = "SETTING_CHANGE";
        public static final String NOTICE_CHANGE = "NOTICE_CHANGE";
        public static final String HOLIDAY_CHANGE = "HOLIDAY_CHANGE";
        public static final String CODE_CHANGE = "CODE_CHANGE";
        public static final String MENU_CHANGE = "MENU_CHANGE";
        public static final String PERMISSION_CHANGE = "PERMISSION_CHANGE";

        private Actions() {
        }
    }

    public record AuditLogRow(Long logId, Long actorId, String actorName, String action, String targetType,
            Long targetId, String beforeJson, String afterJson, String ip, LocalDateTime createdAt) {
    }

    @Mapper
    public interface AuditMapper {
        @Insert("""
                INSERT INTO AUDIT_LOG (ACTOR_ID, ACTION, TARGET_TYPE, TARGET_ID, BEFORE_JSON, AFTER_JSON, IP)
                VALUES (#{actorId}, #{action}, #{targetType}, #{targetId}, #{before}, #{after}, #{ip})
                """)
        void insert(@Param("actorId") long actorId, @Param("action") String action, @Param("targetType") String targetType,
                @Param("targetId") Long targetId, @Param("before") String before, @Param("after") String after,
                @Param("ip") String ip);

        @Select("""
                <script>
                SELECT a.LOG_ID, a.ACTOR_ID, u.NAME AS ACTOR_NAME, a.ACTION, a.TARGET_TYPE, a.TARGET_ID,
                       a.BEFORE_JSON, a.AFTER_JSON, a.IP, a.CREATED_AT
                FROM AUDIT_LOG a JOIN `USER` u ON u.USER_ID = a.ACTOR_ID
                <where>
                  <if test="actorId != null">AND a.ACTOR_ID = #{actorId}</if>
                  <if test="targetType != null and targetType != ''">AND a.TARGET_TYPE = #{targetType}</if>
                  <if test="from != null">AND a.CREATED_AT &gt;= #{from}</if>
                  <if test="to != null">AND a.CREATED_AT &lt; DATE_ADD(#{to}, INTERVAL 1 DAY)</if>
                </where>
                ORDER BY a.LOG_ID DESC
                LIMIT #{limit} OFFSET #{offset}
                </script>
                """)
        List<AuditLogRow> search(@Param("actorId") Long actorId, @Param("targetType") String targetType,
                @Param("from") java.time.LocalDate from, @Param("to") java.time.LocalDate to,
                @Param("limit") int limit, @Param("offset") int offset);

        @Select("""
                <script>
                SELECT COUNT(*) FROM AUDIT_LOG a
                <where>
                  <if test="actorId != null">AND a.ACTOR_ID = #{actorId}</if>
                  <if test="targetType != null and targetType != ''">AND a.TARGET_TYPE = #{targetType}</if>
                  <if test="from != null">AND a.CREATED_AT &gt;= #{from}</if>
                  <if test="to != null">AND a.CREATED_AT &lt; DATE_ADD(#{to}, INTERVAL 1 DAY)</if>
                </where>
                </script>
                """)
        long count(@Param("actorId") Long actorId, @Param("targetType") String targetType,
                @Param("from") java.time.LocalDate from, @Param("to") java.time.LocalDate to);
    }

    private final AuditMapper mapper;
    private final JsonMapper json;

    public AuditLogService(AuditMapper mapper, JsonMapper json) {
        this.mapper = mapper;
        this.json = json;
    }

    public void log(long actorId, String action, String targetType, Long targetId, Object before, Object after) {
        mapper.insert(actorId, action, targetType, targetId, toJson(before), toJson(after), ClientIp.current());
    }

    private String toJson(Object value) {
        return value == null ? null : json.writeValueAsString(value);
    }
}
