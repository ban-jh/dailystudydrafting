package com.dailystudy.api.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dailystudy.api.common.mail.MailService;
import com.dailystudy.api.support.IntegrationTest;
import jakarta.servlet.http.Cookie;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;

class AuthIntegrationTest extends IntegrationTest {

    @MockitoBean
    MailService mailService;

    private Map<String, Object> studentSignup(String email, LocalDate birth) {
        Map<String, Object> body = new HashMap<>();
        body.put("name", "김학생");
        body.put("email", email);
        body.put("password", "abcd1234");
        body.put("birthDate", birth.toString());
        body.put("schoolName", "한빛중학교");
        body.put("schoolLevel", "MIDDLE");
        body.put("grade", "MIDDLE_2");
        body.put("termsAgreed", true);
        return body;
    }

    @Test
    void 학생_가입_14세_미만은_동의_대기_이상은_활성() throws Exception {
        String young = uniqueEmail("young");
        JsonNode r1 = data(doPost("/api/auth/signup/student", null, studentSignup(young, LocalDate.now().minusYears(13))));
        assertThat(r1.path("status").asText()).isEqualTo("CONSENT_PENDING");

        String older = uniqueEmail("older");
        JsonNode r2 = data(doPost("/api/auth/signup/student", null, studentSignup(older, LocalDate.now().minusYears(15))));
        assertThat(r2.path("status").asText()).isEqualTo("ACTIVE");

        doPost("/api/auth/signup/student", null, studentSignup(older, LocalDate.now().minusYears(15)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("DUPLICATED"));
        doGet("/api/auth/check-email?email=" + older, null)
                .andExpect(jsonPath("$.data.available").value(false));
        doGet("/api/auth/check-email?email=" + uniqueEmail("free"), null)
                .andExpect(jsonPath("$.data.available").value(true));
    }

    @Test
    void 가입_입력값_검증() throws Exception {
        Map<String, Object> body = studentSignup(uniqueEmail("bad"), LocalDate.now().minusYears(15));
        body.put("password", "abcdefgh");
        body.put("grade", "HIGH_1");
        doPost("/api/auth/signup/student", null, body)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));
    }

    @Test
    void 같은_Idempotency_Key_가입은_한_번만_처리한다() throws Exception {
        Map<String, Object> body = new HashMap<>(Map.of("name", "보호자", "email", uniqueEmail("parent"),
                "password", "abcd1234!", "phone", "010-2222-3333", "termsAgreed", true));
        String content = json.writeValueAsString(body);
        MvcResult first = mvc.perform(post("/api/auth/signup/parent").header("Idempotency-Key", "k-" + body.get("email"))
                .contentType(MediaType.APPLICATION_JSON).content(content)).andExpect(status().isOk()).andReturn();
        MvcResult second = mvc.perform(post("/api/auth/signup/parent").header("Idempotency-Key", "k-" + body.get("email"))
                .contentType(MediaType.APPLICATION_JSON).content(content)).andExpect(status().isOk()).andReturn();
        assertThat(json.readTree(second.getResponse().getContentAsString()).path("data").path("userId").asLong())
                .isEqualTo(json.readTree(first.getResponse().getContentAsString()).path("data").path("userId").asLong());
    }

    @Test
    void 로그인_재발급_회전_로그아웃() throws Exception {
        String email = uniqueEmail("stu");
        createStudent(email, "MIDDLE_2", "ACTIVE");
        MvcResult login = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("email", email.toUpperCase(), "password", PASSWORD))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.role").value("STUDENT"))
                .andExpect(cookie().httpOnly(AuthController.REFRESH_COOKIE, true))
                .andReturn();
        String refresh = login.getResponse().getCookie(AuthController.REFRESH_COOKIE).getValue();

        MvcResult refreshed = mvc.perform(post("/api/auth/refresh").cookie(new Cookie(AuthController.REFRESH_COOKIE, refresh)))
                .andExpect(status().isOk()).andReturn();
        String rotated = refreshed.getResponse().getCookie(AuthController.REFRESH_COOKIE).getValue();
        assertThat(rotated).isNotEqualTo(refresh);

        // 한 번 쓴 토큰은 다시 쓸 수 없다
        mvc.perform(post("/api/auth/refresh").cookie(new Cookie(AuthController.REFRESH_COOKIE, refresh)))
                .andExpect(status().isUnauthorized());

        mvc.perform(post("/api/auth/logout").cookie(new Cookie(AuthController.REFRESH_COOKIE, rotated)))
                .andExpect(status().isOk());
        mvc.perform(post("/api/auth/refresh").cookie(new Cookie(AuthController.REFRESH_COOKIE, rotated)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void 로그인_5회_실패하면_잠긴다() throws Exception {
        String email = uniqueEmail("lock");
        createStudent(email, "MIDDLE_2", "ACTIVE");
        Map<String, String> wrong = Map.of("email", email, "password", "wrong-pass1");
        for (int i = 0; i < 4; i++) {
            doPost("/api/auth/login", null, wrong).andExpect(status().isUnauthorized());
        }
        doPost("/api/auth/login", null, wrong).andExpect(status().isLocked());
        doPost("/api/auth/login", null, Map.of("email", email, "password", PASSWORD))
                .andExpect(status().isLocked()).andExpect(jsonPath("$.error").value("LOGIN_LOCKED"));
    }

    @Test
    void 학생_로그인과_관리자_로그인은_서로의_계정을_받지_않는다() throws Exception {
        String admin = uniqueEmail("adm");
        createAdmin(admin);
        doPost("/api/auth/login", null, Map.of("email", admin, "password", PASSWORD)).andExpect(status().isUnauthorized());
        String student = uniqueEmail("stu");
        createStudent(student, "MIDDLE_2", "ACTIVE");
        doPost("/api/admin/auth/login", null, Map.of("email", student, "password", PASSWORD)).andExpect(status().isUnauthorized());

        adminLogin(admin);
        Integer audits = jdbc.queryForObject(
                "SELECT COUNT(*) FROM AUDIT_LOG a JOIN `USER` u ON u.USER_ID = a.ACTOR_ID WHERE u.LOGIN_ID = ? AND a.ACTION = 'ADMIN_LOGIN'",
                Integer.class, admin);
        assertThat(audits).isEqualTo(1);
    }

    @Test
    void 내_정보와_비밀번호_변경() throws Exception {
        String email = uniqueEmail("me");
        createParent(email);
        String token = login(email);
        doGet("/api/me", token).andExpect(jsonPath("$.data.email").value(email)).andExpect(jsonPath("$.data.role").value("PARENT"));

        doPut("/api/me/password", token, Map.of("currentPassword", "nope1234", "newPassword", "newpass12"))
                .andExpect(status().isBadRequest());
        doPut("/api/me/password", token, Map.of("currentPassword", PASSWORD, "newPassword", "newpass12"))
                .andExpect(status().isOk());
        doPost("/api/auth/login", null, Map.of("email", email, "password", PASSWORD)).andExpect(status().isUnauthorized());
        doPost("/api/auth/login", null, Map.of("email", email, "password", "newpass12")).andExpect(status().isOk());
    }

    @Test
    void 비밀번호_찾기_인증번호_확인_후_재설정() throws Exception {
        String email = uniqueEmail("reset");
        createParent(email);
        doPost("/api/auth/verification", null, Map.of("email", email, "purpose", "RESET_PASSWORD")).andExpect(status().isOk());
        ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);
        verify(mailService).sendVerificationCode(eq(email), code.capture());

        doPost("/api/auth/verification/confirm", null, Map.of("email", email, "purpose", "RESET_PASSWORD", "code",
                code.getValue().equals("000000") ? "111111" : "000000")).andExpect(status().isBadRequest());
        JsonNode confirmed = data(doPost("/api/auth/verification/confirm", null,
                Map.of("email", email, "purpose", "RESET_PASSWORD", "code", code.getValue())));
        String vt = confirmed.path("verificationToken").asText();

        doPost("/api/auth/reset-password", null, Map.of("verificationToken", vt, "newPassword", "fresh1234")).andExpect(status().isOk());
        doPost("/api/auth/reset-password", null, Map.of("verificationToken", vt, "newPassword", "fresh1234"))
                .andExpect(status().isConflict());
        doPost("/api/auth/login", null, Map.of("email", email, "password", "fresh1234")).andExpect(status().isOk());

        // 재발송은 1분 간격
        doPost("/api/auth/verification", null, Map.of("email", email, "purpose", "RESET_PASSWORD")).andExpect(status().isConflict());
        // 가입하지 않은 이메일도 같은 응답(메일은 보내지 않는다)
        doPost("/api/auth/verification", null, Map.of("email", uniqueEmail("none"), "purpose", "RESET_PASSWORD"))
                .andExpect(status().isOk());
        verify(mailService, org.mockito.Mockito.times(1)).sendVerificationCode(anyString(), anyString());
    }

    @Test
    void 역할별_메뉴_트리와_다른_역할_경로_차단() throws Exception {
        String student = uniqueEmail("stu");
        createStudent(student, "MIDDLE_2", "ACTIVE");
        String st = login(student);
        JsonNode menus = data(doGet("/api/user/menus", st));
        List<String> codes = new java.util.ArrayList<>();
        menus.forEach(m -> codes.add(m.path("menuCode").asText()));
        assertThat(codes).contains("ST-01", "ST-07").doesNotContain("PA-01");

        doGet("/api/admin/menus", st).andExpect(status().isForbidden());
        doGet("/api/user/parent/children", st).andExpect(status().isForbidden());

        String admin = newAdminToken();
        JsonNode adminMenus = data(doGet("/api/admin/menus", admin));
        assertThat(adminMenus.get(0).path("children").size()).isGreaterThan(0);
        doGet("/api/user/menus", admin).andExpect(status().isForbidden());
    }

    @Test
    void 정지된_계정은_토큰이_있어도_막힌다() throws Exception {
        String email = uniqueEmail("susp");
        long id = createStudent(email, "MIDDLE_2", "ACTIVE");
        String token = login(email);
        jdbc.update("UPDATE `USER` SET STATUS = 'SUSPENDED' WHERE USER_ID = ?", id);
        doGet("/api/me", token).andExpect(status().isForbidden()).andExpect(jsonPath("$.error").value("ACCOUNT_SUSPENDED"));
        doPost("/api/auth/login", null, Map.of("email", email, "password", PASSWORD))
                .andExpect(jsonPath("$.error").value("ACCOUNT_SUSPENDED"));
    }

    @Test
    void 토큰_없이_보호_API를_부르면_401() throws Exception {
        doGet("/api/me", null).andExpect(status().isUnauthorized());
        doGet("/api/user/student/today", "not-a-token").andExpect(status().isUnauthorized());
    }

    @Test
    void 공개_상태와_공통코드() throws Exception {
        doGet("/api/public/status", null)
                .andExpect(jsonPath("$.data.maintenance").value(false))
                .andExpect(jsonPath("$.data.signupEnabled").value(true));
        JsonNode codes = data(doGet("/api/public/codes?groups=GRADE,USER_ROLE", null));
        assertThat(codes.path("GRADE").size()).isEqualTo(6);
        assertThat(codes.path("USER_ROLE").get(0).path("displayName").asText()).isEqualTo("학생");
    }
}
