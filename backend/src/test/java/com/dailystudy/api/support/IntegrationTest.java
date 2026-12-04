package com.dailystudy.api.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.mariadb.MariaDBContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 통합 테스트 기반. Docker 로 MariaDB·Redis 를 한 번 띄워 모든 테스트 클래스가 함께 쓴다(Flyway 로 스키마·시드 적용).
 * 테스트끼리 데이터가 섞이지 않도록 사용자·과목 등은 매번 새로 만든다(고유 이메일).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class IntegrationTest {

    public static final String PASSWORD = "Passw0rd!";

    @ServiceConnection
    static final MariaDBContainer MARIADB = new MariaDBContainer("mariadb:11.8")
            .withCommand("--character-set-server=utf8mb4", "--collation-server=utf8mb4_unicode_ci");

    @ServiceConnection(name = "redis")
    static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    static {
        MARIADB.start();
        REDIS.start();
    }

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected JsonMapper json;

    @Autowired
    protected JdbcTemplate jdbc;

    @Autowired
    protected PasswordEncoder encoder;

    private static String passwordHash;

    protected static String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8) + "@test.local";
    }

    protected String passwordHash() {
        if (passwordHash == null) {
            passwordHash = encoder.encode(PASSWORD);
        }
        return passwordHash;
    }

    protected long insertUser(String email, String role, String status, String name, String phone) {
        jdbc.update("""
                INSERT INTO `USER` (LOGIN_ID, EMAIL, PASSWORD_HASH, NAME, PHONE, ROLE, STATUS, TERMS_AGREED_AT)
                VALUES (?, ?, ?, ?, ?, ?, ?, NOW())
                """, email, email, passwordHash(), name, phone, role, status);
        return jdbc.queryForObject("SELECT USER_ID FROM `USER` WHERE LOGIN_ID = ?", Long.class, email);
    }

    protected long createStudent(String email, String grade, String status) {
        long id = insertUser(email, "STUDENT", status, "학생", null);
        jdbc.update("""
                INSERT INTO STUDENT_PROFILE (USER_ID, BIRTH_DATE, SCHOOL_NAME, SCHOOL_LEVEL, GRADE)
                VALUES (?, ?, '테스트중학교', ?, ?)
                """, id, LocalDate.of(2012, 3, 1), grade.substring(0, grade.indexOf('_')), grade);
        return id;
    }

    protected long createParent(String email) {
        return insertUser(email, "PARENT", "ACTIVE", "학부모", "010-1234-5678");
    }

    protected long createAdmin(String email) {
        return insertUser(email, "ADMIN", "ACTIVE", "관리자", null);
    }

    protected String login(String email) throws Exception {
        return token(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("email", email, "password", PASSWORD)))));
    }

    protected String adminLogin(String email) throws Exception {
        return token(mvc.perform(post("/api/admin/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("email", email, "password", PASSWORD)))));
    }

    private String token(ResultActions result) throws Exception {
        JsonNode body = body(result);
        if (!body.path("success").asBoolean()) {
            throw new IllegalStateException("로그인 실패: " + body);
        }
        return body.path("data").path("accessToken").asText();
    }

    protected String newAdminToken() throws Exception {
        String email = uniqueEmail("admin");
        createAdmin(email);
        return adminLogin(email);
    }

    protected JsonNode body(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder, String token) {
        return token == null ? builder : builder.header("Authorization", "Bearer " + token);
    }

    protected ResultActions doGet(String path, String token) throws Exception {
        return mvc.perform(auth(get(path), token));
    }

    protected ResultActions doPost(String path, String token, Object body) throws Exception {
        return mvc.perform(auth(post(path), token).contentType(MediaType.APPLICATION_JSON)
                .content(body == null ? "{}" : json.writeValueAsString(body)));
    }

    protected ResultActions doPut(String path, String token, Object body) throws Exception {
        return mvc.perform(auth(put(path), token).contentType(MediaType.APPLICATION_JSON)
                .content(body == null ? "{}" : json.writeValueAsString(body)));
    }

    protected ResultActions doDelete(String path, String token) throws Exception {
        return mvc.perform(auth(delete(path), token));
    }

    protected JsonNode data(ResultActions result) throws Exception {
        JsonNode body = body(result);
        if (!body.path("success").asBoolean()) {
            throw new IllegalStateException("요청 실패: " + body);
        }
        return body.path("data");
    }
}
