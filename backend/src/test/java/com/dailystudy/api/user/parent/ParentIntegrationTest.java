package com.dailystudy.api.user.parent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dailystudy.api.support.ContentFixture;
import com.dailystudy.api.support.IntegrationTest;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import tools.jackson.databind.JsonNode;

/** 학생-학부모 연결과 노출 범위 (20_개발진행순서 8단계 완료 기준) */
class ParentIntegrationTest extends IntegrationTest {

    record Student(long id, String token) {
    }

    private Student student(String status) throws Exception {
        String email = uniqueEmail("child");
        long id = createStudent(email, "MIDDLE_1", status);
        return new Student(id, login(email));
    }

    private String parent() throws Exception {
        String email = uniqueEmail("parent");
        createParent(email);
        return login(email);
    }

    private String code(String studentToken) throws Exception {
        return data(doPost("/api/user/student/link-code", studentToken, Map.of())).path("code").asText();
    }

    private long link(String parentToken, Student s) throws Exception {
        long linkId = data(doPost("/api/user/parent/links", parentToken, Map.of("code", code(s.token())))).path("linkId").asLong();
        data(doPost("/api/user/student/guardians/" + linkId + "/approve", s.token(), Map.of()));
        return linkId;
    }

    @Test
    void 연결_코드_입력_승인_후에만_자녀_결과를_본다_답안은_없다() throws Exception {
        Student s = student("ACTIVE");
        String p = parent();
        String code = code(s.token());
        assertThat(code).hasSize(8);

        JsonNode pending = data(doPost("/api/user/parent/links", p, Map.of("code", code.toLowerCase())));
        assertThat(pending.path("status").asText()).isEqualTo("PENDING");
        doPost("/api/user/parent/links", p, Map.of("code", code)).andExpect(status().isConflict());
        // 승인 전에는 자녀가 아니다
        assertThat(data(doGet("/api/user/parent/children", p)).size()).isZero();
        doGet("/api/user/parent/children/" + s.id() + "/attempts", p).andExpect(status().isNotFound());

        JsonNode guardians = data(doGet("/api/user/student/guardians", s.token()));
        assertThat(guardians.get(0).path("parentEmail").asText()).contains("***");
        data(doPost("/api/user/student/guardians/" + pending.path("linkId").asLong() + "/approve", s.token(), Map.of()));

        JsonNode children = data(doGet("/api/user/parent/children", p));
        assertThat(children.get(0).path("studentId").asLong()).isEqualTo(s.id());

        // 자녀가 문제를 풀면 학부모는 점수만 본다
        String admin = newAdminToken();
        ContentFixture fx = new ContentFixture(this, admin);
        long subject = fx.subject("MIDDLE_1");
        long chapter = fx.chapter(subject, null, "자연수");
        fx.approvedPackage(chapter);
        fx.publishOn(LocalDate.now(ZoneId.of("Asia/Seoul")), "MIDDLE_1", chapter);
        data(doPut("/api/user/student/courses", s.token(), List.of(Map.of("subjectId", subject))));
        mvc.perform(post("/api/user/student/chapters/" + chapter + "/attempts").header("Authorization", "Bearer " + s.token())
                .header("Idempotency-Key", UUID.randomUUID().toString()).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("set", "BASIC", "answers", List.of())))).andExpect(status().isOk());

        JsonNode attempts = data(doGet("/api/user/parent/children/" + s.id() + "/attempts?subjectId=" + subject, p));
        assertThat(attempts.path("totalCount").asInt()).isEqualTo(1);
        JsonNode item = attempts.path("items").get(0);
        assertThat(item.path("score").asInt()).isZero();
        assertThat(item.path("totalCount").asInt()).isEqualTo(5);
        String raw = attempts.toString();
        assertThat(raw).doesNotContain("answer").doesNotContain("choice").doesNotContain("isCorrect").doesNotContain("questions");

        // 연결되지 않은 다른 학생은 조회할 수 없다
        Student other = student("ACTIVE");
        doGet("/api/user/parent/children/" + other.id() + "/attempts", p).andExpect(status().isNotFound());

        // 연결 해제 후에는 볼 수 없다
        data(doDelete("/api/user/parent/links/" + pending.path("linkId").asLong(), p));
        doGet("/api/user/parent/children/" + s.id() + "/attempts", p).andExpect(status().isNotFound());
    }

    @Test
    void 십사세_미만_자녀는_연결된_보호자가_동의하면_활성이_된다() throws Exception {
        Student s = student("CONSENT_PENDING");
        String p = parent();
        long linkId = data(doPost("/api/user/parent/links", p, Map.of("code", code(s.token())))).path("linkId").asLong();
        doPost("/api/user/parent/links/" + linkId + "/consent", p, Map.of()).andExpect(status().isConflict());
        data(doPost("/api/user/student/guardians/" + linkId + "/approve", s.token(), Map.of()));

        JsonNode links = data(doGet("/api/user/parent/links", p));
        assertThat(links.get(0).path("consentRequired").asBoolean()).isTrue();
        JsonNode consented = data(doPost("/api/user/parent/links/" + linkId + "/consent", p, Map.of()));
        assertThat(consented.path("consentGivenAt").isNull()).isFalse();
        String status = jdbc.queryForObject("SELECT STATUS FROM `USER` WHERE USER_ID = ?", String.class, s.id());
        assertThat(status).isEqualTo("ACTIVE");
        doPost("/api/user/parent/links/" + linkId + "/consent", p, Map.of()).andExpect(status().isConflict());
    }

    @Test
    void 보호자는_최대_2명_재발급하면_이전_코드는_무효_만료된_코드는_거부() throws Exception {
        Student s = student("ACTIVE");
        link(parent(), s);
        link(parent(), s);
        String third = parent();
        doPost("/api/user/parent/links", third, Map.of("code", code(s.token()))).andExpect(status().isConflict());

        Student s2 = student("ACTIVE");
        String oldCode = code(s2.token());
        String newCode = code(s2.token());
        assertThat(newCode).isNotEqualTo(oldCode);
        doPost("/api/user/parent/links", third, Map.of("code", oldCode)).andExpect(status().isBadRequest());
        jdbc.update("UPDATE LINK_CODE SET EXPIRES_AT = DATE_SUB(NOW(), INTERVAL 1 HOUR) WHERE STUDENT_ID = ?", s2.id());
        doPost("/api/user/parent/links", third, Map.of("code", newCode)).andExpect(status().isBadRequest());
    }

    @Test
    void 학생은_연결_요청을_거절하고_해제할_수_있다() throws Exception {
        Student s = student("ACTIVE");
        String p = parent();
        long linkId = data(doPost("/api/user/parent/links", p, Map.of("code", code(s.token())))).path("linkId").asLong();
        data(doPost("/api/user/student/guardians/" + linkId + "/reject", s.token(), Map.of()));
        assertThat(data(doGet("/api/user/student/guardians", s.token())).size()).isZero();
        // 거절된 뒤 다시 요청할 수 있다
        long again = data(doPost("/api/user/parent/links", p, Map.of("code", code(s.token())))).path("linkId").asLong();
        data(doPost("/api/user/student/guardians/" + again + "/approve", s.token(), Map.of()));
        data(doDelete("/api/user/student/guardians/" + again, s.token()));
        assertThat(data(doGet("/api/user/parent/children", p)).size()).isZero();
        // 다른 학생의 연결은 건드릴 수 없다
        doPost("/api/user/student/guardians/" + again + "/approve", student("ACTIVE").token(), Map.of())
                .andExpect(status().isNotFound());
    }

    @Test
    void 보호자_정보_조회_수정() throws Exception {
        String p = parent();
        data(doPut("/api/user/parent/profile", p, Map.of("name", "김보호", "phone", "010-9876-5432")));
        JsonNode profile = data(doGet("/api/user/parent/profile", p));
        assertThat(profile.path("name").asText()).isEqualTo("김보호");
        assertThat(profile.path("phone").asText()).isEqualTo("010-9876-5432");
        doPut("/api/user/parent/profile", p, Map.of("name", "x", "phone", "123")).andExpect(status().isBadRequest());
    }
}
