package com.dailystudy.api.admin.system;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dailystudy.api.auth.AuthController;
import com.dailystudy.api.common.mail.MailService;
import com.dailystudy.api.support.ContentFixture;
import com.dailystudy.api.support.IntegrationTest;
import jakarta.servlet.http.Cookie;
import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;

/** AD-07 설정·공지·감사 로그, AD-11 공휴일, AD-12 사용자 (20_개발진행순서 10단계 완료 기준) */
class SystemIntegrationTest extends IntegrationTest {

    @MockitoBean
    MailService mailService;

    private void setSetting(String admin, String key, String value) throws Exception {
        data(doPut("/api/admin/settings", admin, Map.of("settings", Map.of(key, value))));
    }

    @Test
    void 점검_모드를_켜면_학생_학부모는_503_관리자는_그대로() throws Exception {
        String admin = newAdminToken();
        String email = uniqueEmail("st");
        createStudent(email, "MIDDLE_1", "ACTIVE");
        String student = login(email);
        try {
            setSetting(admin, "MAINTENANCE_MODE", "true");
            doGet("/api/user/student/today", student)
                    .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.error").value("MAINTENANCE"));
            doPost("/api/auth/login", null, Map.of("email", email, "password", PASSWORD)).andExpect(status().isServiceUnavailable());
            doGet("/api/me", student).andExpect(status().isServiceUnavailable());
            doGet("/api/public/status", null).andExpect(jsonPath("$.data.maintenance").value(true));
            doGet("/api/admin/settings", admin).andExpect(status().isOk());
            doGet("/api/me", admin).andExpect(status().isOk());
        } finally {
            setSetting(admin, "MAINTENANCE_MODE", "false");
        }
        doGet("/api/user/student/today", student).andExpect(status().isOk());

        JsonNode history = data(doGet("/api/admin/settings/history?settingKey=MAINTENANCE_MODE", admin));
        assertThat(history.path("totalCount").asInt()).isGreaterThanOrEqualTo(2);
        assertThat(history.path("items").get(0).path("afterValue").asText()).isEqualTo("false");
        JsonNode audits = data(doGet("/api/admin/audit-logs?targetType=SERVICE_SETTING&from=" + LocalDate.now().minusDays(1), admin));
        assertThat(audits.path("totalCount").asInt()).isGreaterThanOrEqualTo(2);
    }

    @Test
    void 설정값_검증과_필수_구성_기준_변경_시_누락_재계산() throws Exception {
        String admin = newAdminToken();
        doPut("/api/admin/settings", admin, Map.of("settings", Map.of("MIN_BASIC_QUESTIONS", "abc"))).andExpect(status().isBadRequest());
        doPut("/api/admin/settings", admin, Map.of("settings", Map.of("UNKNOWN_KEY", "1"))).andExpect(status().isBadRequest());
        doPut("/api/admin/settings", admin, Map.of("settings", Map.of("TIMEZONE", "Mars/Base"))).andExpect(status().isBadRequest());

        ContentFixture fx = new ContentFixture(this, admin);
        long pkg = fx.newPackage(fx.chapter(fx.subject("MIDDLE_1"), null, "c"));
        fx.fill(pkg);
        assertThat(fx.detail(pkg).path("packageInfo").path("completeness").asText()).isEqualTo("COMPLETE");
        try {
            setSetting(admin, "MIN_BASIC_QUESTIONS", "6");
            assertThat(fx.detail(pkg).path("packageInfo").path("missingItems").toString()).contains("기본 문제 6문항 이상 필요");
        } finally {
            setSetting(admin, "MIN_BASIC_QUESTIONS", "5");
        }
        assertThat(fx.detail(pkg).path("packageInfo").path("completeness").asText()).isEqualTo("COMPLETE");
    }

    @Test
    void 공지_작성_게시_종료() throws Exception {
        String admin = newAdminToken();
        JsonNode draft = data(doPost("/api/admin/notices", admin, Map.of("title", "점검 안내", "body", "토요일 새벽 점검")));
        long id = draft.path("noticeId").asLong();
        assertThat(draft.path("status").asText()).isEqualTo("DRAFT");
        assertThat(data(doGet("/api/public/status", null)).path("notices").toString()).doesNotContain("\"noticeId\":" + id + ",");

        data(doPut("/api/admin/notices/" + id, admin, Map.of("status", "PUBLISHED")));
        assertThat(data(doGet("/api/public/status", null)).path("notices").toString()).contains("토요일 새벽 점검");
        data(doPut("/api/admin/notices/" + id, admin, Map.of("status", "ENDED")));
        assertThat(data(doGet("/api/public/status", null)).path("notices").toString()).doesNotContain("토요일 새벽 점검");
        doPut("/api/admin/notices/" + id, admin, Map.of("status", "WRONG")).andExpect(status().isBadRequest());
        assertThat(data(doGet("/api/admin/notices?status=ENDED", admin)).path("totalCount").asInt()).isGreaterThanOrEqualTo(1);
        assertThat(data(doGet("/api/admin/notices/" + id, admin)).path("title").asText()).isEqualTo("점검 안내");
    }

    @Test
    void 공휴일_등록_수정_삭제() throws Exception {
        String admin = newAdminToken();
        assertThat(data(doGet("/api/admin/holidays?year=2027", admin)).size()).isEqualTo(24);
        String date = "2031-0" + (1 + (int) (Math.random() * 9)) + "-1" + (int) (Math.random() * 9);
        JsonNode created = data(doPost("/api/admin/holidays", admin, Map.of("holidayDate", date, "name", "개교기념 임시 휴무",
                "holidayType", "TEMPORARY")));
        long id = created.path("holidayId").asLong();
        doPost("/api/admin/holidays", admin, Map.of("holidayDate", date, "name", "중복", "holidayType", "LEGAL"))
                .andExpect(status().isConflict());
        JsonNode updated = data(doPut("/api/admin/holidays/" + id, admin, Map.of("applyYn", "N")));
        assertThat(updated.path("applyYn").asText()).isEqualTo("N");
        data(doDelete("/api/admin/holidays/" + id, admin));
        doDelete("/api/admin/holidays/" + id, admin).andExpect(status().isNotFound());
    }

    @Test
    void 사용자_정지_시_기존_로그인이_끊기고_역할_변경과_비밀번호_초기화() throws Exception {
        String admin = newAdminToken();
        String email = uniqueEmail("target");
        long id = createParent(email);
        MvcResult login = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("email", email, "password", PASSWORD)))).andReturn();
        String access = json.readTree(login.getResponse().getContentAsString()).path("data").path("accessToken").asText();
        String refresh = login.getResponse().getCookie(AuthController.REFRESH_COOKIE).getValue();

        JsonNode list = data(doGet("/api/admin/users?keyword=" + email.substring(0, 12) + "&role=PARENT", admin));
        assertThat(list.path("items").get(0).path("userId").asLong()).isEqualTo(id);
        JsonNode detail = data(doGet("/api/admin/users/" + id, admin));
        assertThat(detail.toString()).doesNotContain("score");

        data(doPut("/api/admin/users/" + id + "/status", admin, Map.of("status", "SUSPENDED")));
        doGet("/api/me", access).andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/refresh").cookie(new Cookie(AuthController.REFRESH_COOKIE, refresh)))
                .andExpect(status().isUnauthorized());
        data(doPut("/api/admin/users/" + id + "/status", admin, Map.of("status", "ACTIVE")));

        data(doPut("/api/admin/users/" + id + "/role", admin, Map.of("role", "ADMIN")));
        doPut("/api/admin/users/" + id + "/role", admin, Map.of("role", "STUDENT")).andExpect(status().isConflict());
        String newAdmin = adminLogin(email);
        long adminId = data(doGet("/api/me", newAdmin)).path("userId").asLong();
        doPut("/api/admin/users/" + adminId + "/role", newAdmin, Map.of("role", "PARENT")).andExpect(status().isConflict());

        when(mailService.sendPasswordResetGuide(anyString(), anyString())).thenReturn(true);
        data(doPost("/api/admin/users/" + id + "/password-reset", admin, Map.of()));
        verify(mailService).sendPasswordResetGuide(eq(email), anyString());
        doPost("/api/admin/auth/login", null, Map.of("email", email, "password", PASSWORD)).andExpect(status().isUnauthorized());

        JsonNode audits = data(doGet("/api/admin/audit-logs?targetType=USER", admin));
        assertThat(audits.toString()).contains("USER_STATUS_CHANGE").contains("USER_ROLE_CHANGE").contains("USER_PASSWORD_RESET");
    }
}
