package com.dailystudy.api.common.user;

import java.time.LocalDate;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** USER, STUDENT_PROFILE 공통 조회·변경. 여러 기능(인증, 학생, 학부모, 관리자)이 함께 쓴다. */
@Mapper
public interface UserMapper {

    record UserRow(Long userId, String loginId, String email, String passwordHash, String name, String phone,
            String role, String status, LocalDateTime lastLoginAt, LocalDateTime createdAt) {
    }

    record StudentProfileRow(Long userId, LocalDate birthDate, String schoolName, String schoolLevel, String grade) {
    }

    class NewUser {
        public Long userId;
        public String email;
        public String passwordHash;
        public String name;
        public String phone;
        public String role;
        public String status;
    }

    String USER_COLUMNS = "USER_ID, LOGIN_ID, EMAIL, PASSWORD_HASH, NAME, PHONE, ROLE, STATUS, LAST_LOGIN_AT, CREATED_AT";

    @Select("SELECT " + USER_COLUMNS + " FROM `USER` WHERE USER_ID = #{userId}")
    UserRow findById(long userId);

    @Select("SELECT " + USER_COLUMNS + " FROM `USER` WHERE LOGIN_ID = #{loginId}")
    UserRow findByLoginId(String loginId);

    @Select("SELECT COUNT(*) > 0 FROM `USER` WHERE LOGIN_ID = #{email} OR EMAIL = #{email}")
    boolean existsByEmail(String email);

    @Insert("""
            INSERT INTO `USER` (LOGIN_ID, EMAIL, PASSWORD_HASH, NAME, PHONE, ROLE, STATUS, TERMS_AGREED_AT)
            VALUES (#{email}, #{email}, #{passwordHash}, #{name}, #{phone}, #{role}, #{status}, NOW())
            """)
    @Options(useGeneratedKeys = true, keyProperty = "userId", keyColumn = "USER_ID")
    void insert(NewUser user);

    @Insert("""
            INSERT INTO STUDENT_PROFILE (USER_ID, BIRTH_DATE, SCHOOL_NAME, SCHOOL_LEVEL, GRADE, CREATED_BY)
            VALUES (#{userId}, #{birthDate}, #{schoolName}, #{schoolLevel}, #{grade}, #{userId})
            """)
    void insertStudentProfile(StudentProfileRow profile);

    @Select("SELECT USER_ID, BIRTH_DATE, SCHOOL_NAME, SCHOOL_LEVEL, GRADE FROM STUDENT_PROFILE WHERE USER_ID = #{userId}")
    StudentProfileRow findStudentProfile(long userId);

    @Update("""
            UPDATE STUDENT_PROFILE SET SCHOOL_NAME = #{schoolName}, SCHOOL_LEVEL = #{schoolLevel}, GRADE = #{grade},
                   UPDATED_BY = #{userId}
            WHERE USER_ID = #{userId}
            """)
    int updateStudentProfile(StudentProfileRow profile);

    @Update("UPDATE `USER` SET NAME = #{name}, PHONE = #{phone}, UPDATED_BY = #{userId} WHERE USER_ID = #{userId}")
    int updateNameAndPhone(@Param("userId") long userId, @Param("name") String name, @Param("phone") String phone);

    @Update("UPDATE `USER` SET PASSWORD_HASH = #{hash}, UPDATED_BY = #{actorId} WHERE USER_ID = #{userId}")
    int updatePassword(@Param("userId") long userId, @Param("hash") String hash, @Param("actorId") long actorId);

    @Update("UPDATE `USER` SET LAST_LOGIN_AT = NOW() WHERE USER_ID = #{userId}")
    void touchLastLogin(long userId);

    @Update("UPDATE `USER` SET STATUS = #{status}, UPDATED_BY = #{actorId} WHERE USER_ID = #{userId}")
    int updateStatus(@Param("userId") long userId, @Param("status") String status, @Param("actorId") long actorId);

    @Update("UPDATE `USER` SET ROLE = #{role}, UPDATED_BY = #{actorId} WHERE USER_ID = #{userId}")
    int updateRole(@Param("userId") long userId, @Param("role") String role, @Param("actorId") long actorId);
}
