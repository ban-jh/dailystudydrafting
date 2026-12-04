package com.dailystudy.api.admin.content;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dailystudy.api.support.ContentFixture;
import com.dailystudy.api.support.IntegrationTest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import tools.jackson.databind.JsonNode;

class ContentIntegrationTest extends IntegrationTest {

    String admin;
    ContentFixture fx;

    @BeforeEach
    void setUp() throws Exception {
        admin = newAdminToken();
        fx = new ContentFixture(this, admin);
    }

    @Test
    void 과목_교과서_챕터_등록_수정_비활성화_정렬() throws Exception {
        long subject = fx.subject("MIDDLE_2");
        doPost("/api/admin/subjects", admin, Map.of("name", "x", "schoolLevel", "MIDDLE", "grade", "HIGH_1"))
                .andExpect(status().isBadRequest());
        long tb = fx.textbook(subject, "천재");
        long c1 = fx.chapter(subject, tb, "1. 수와 식");
        long c2 = fx.chapter(subject, tb, "2. 방정식");
        long common = fx.chapter(subject, null, "공통 단원");

        assertThat(data(doGet("/api/admin/chapters/" + c1, admin)).path("textbookName").asText()).isEqualTo("천재 수학");
        doGet("/api/admin/chapters/999999", admin).andExpect(status().isNotFound());
        JsonNode list = data(doGet("/api/admin/subjects/" + subject + "/chapters?textbookId=" + tb, admin));
        assertThat(list.size()).isEqualTo(2);
        assertThat(data(doGet("/api/admin/subjects/" + subject + "/chapters?common=true", admin)).size()).isEqualTo(1);
        assertThat(data(doGet("/api/admin/subjects/" + subject + "/chapters", admin)).size()).isEqualTo(3);

        data(doPut("/api/admin/subjects/" + subject + "/chapters/order?textbookId=" + tb, admin, Map.of("chapterIds", List.of(c2, c1))));
        JsonNode reordered = data(doGet("/api/admin/subjects/" + subject + "/chapters?textbookId=" + tb, admin));
        assertThat(reordered.get(0).path("chapterId").asLong()).isEqualTo(c2);
        doPut("/api/admin/subjects/" + subject + "/chapters/order?textbookId=" + tb, admin, Map.of("chapterIds", List.of(c1)))
                .andExpect(status().isBadRequest());

        // 다른 과목의 교과서로 챕터를 만들 수 없다
        long other = fx.subject("MIDDLE_2");
        doPost("/api/admin/subjects/" + other + "/chapters", admin, Map.of("title", "x", "textbookId", tb))
                .andExpect(status().isBadRequest());

        data(doPut("/api/admin/textbooks/" + tb, admin, Map.of("useYn", "N")));
        assertThat(data(doGet("/api/admin/subjects/" + subject + "/textbooks", admin)).size()).isZero();
        assertThat(data(doGet("/api/admin/subjects/" + subject + "/textbooks?includeInactive=true", admin)).size()).isEqualTo(1);
        data(doPut("/api/admin/chapters/" + common, admin, Map.of("title", "공통 단원(수정)", "useYn", "N")));
        data(doPut("/api/admin/subjects/" + subject, admin, Map.of("name", "수학(개정)")));
        assertThat(data(doGet("/api/admin/subjects/" + subject, admin)).path("textbookCount").asInt()).isEqualTo(1);
        assertThat(data(doGet("/api/admin/subjects?grade=MIDDLE_2", admin)).size()).isGreaterThanOrEqualTo(2);
    }

    @Test
    void 필수_구성이_채워지면_COMPLETE_누락이면_항목을_표시한다() throws Exception {
        long subject = fx.subject("MIDDLE_2");
        long chapter = fx.chapter(subject, null, "일차방정식");
        long pkg = fx.newPackage(chapter);

        JsonNode empty = fx.detail(pkg).path("packageInfo");
        assertThat(empty.path("completeness").asText()).isEqualTo("INCOMPLETE");
        assertThat(empty.path("missingItems").toString()).contains("학습자료 1건 이상 필요").contains("기본 문제 5문항 이상 필요");

        // 검수 요청은 필수 구성 완료 후에만
        doPost("/api/admin/packages/" + pkg + "/submit", admin, Map.of())
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("INVALID_STATE"));

        fx.fill(pkg);
        JsonNode full = fx.detail(pkg);
        assertThat(full.path("packageInfo").path("completeness").asText()).isEqualTo("COMPLETE");
        assertThat(full.path("questions").size()).isEqualTo(9);

        // 문항을 지우면 다시 누락
        long anyAdvanced = -1;
        for (JsonNode q : full.path("questions")) {
            if (q.path("questionSet").asText().equals("ADVANCED")) anyAdvanced = q.path("questionId").asLong();
        }
        data(doDelete("/api/admin/packages/" + pkg + "/questions/" + anyAdvanced, admin));
        assertThat(fx.detail(pkg).path("packageInfo").path("missingItems").toString()).contains("심화 문제 3문항 이상 필요(현재 2문항)");
    }

    @Test
    void 문항_입력_검증() throws Exception {
        long pkg = fx.newPackage(fx.chapter(fx.subject("MIDDLE_2"), null, "c"));
        Map<String, Object> twoCorrect = ContentFixture.mcQuestion("BASIC", "q", 0);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> choices = new ArrayList<>((List<Map<String, Object>>) twoCorrect.get("choices"));
        choices.set(1, Map.of("bodyMd", "q 보기 2", "isCorrect", true));
        twoCorrect.put("choices", choices);
        doPost("/api/admin/packages/" + pkg + "/questions", admin, twoCorrect).andExpect(status().isBadRequest());

        Map<String, Object> noAnswer = ContentFixture.shortQuestion("BASIC", "q", "");
        doPost("/api/admin/packages/" + pkg + "/questions", admin, noAnswer).andExpect(status().isBadRequest());

        JsonNode q = data(doPost("/api/admin/packages/" + pkg + "/questions", admin, ContentFixture.mcQuestion("CHECK", "확인", 2)));
        assertThat(q.path("choices").get(0).path("label").asText()).isEqualTo("①");
        long qid = q.path("questionId").asLong();
        JsonNode updated = data(doPut("/api/admin/packages/" + pkg + "/questions/" + qid, admin,
                ContentFixture.shortQuestion("CHECK", "확인(단답)", "3")));
        assertThat(updated.path("questionType").asText()).isEqualTo("SHORT_ANSWER");
        assertThat(updated.path("choices").size()).isZero();
    }

    @Test
    void 검수_상태_전이와_승인본_보호() throws Exception {
        long chapter = fx.chapter(fx.subject("MIDDLE_2"), null, "c");
        long pkg = fx.newPackage(chapter);
        fx.fill(pkg);

        doPost("/api/admin/packages/" + pkg + "/approve", admin, Map.of()).andExpect(status().isConflict());
        data(doPost("/api/admin/packages/" + pkg + "/submit", admin, Map.of()));
        // 검수 중에는 수정 불가
        doPost("/api/admin/packages/" + pkg + "/materials", admin, Map.of("title", "t", "bodyMd", "b", "source", "s"))
                .andExpect(status().isConflict());
        doPost("/api/admin/packages/" + pkg + "/reject", admin, Map.of()).andExpect(status().isBadRequest());
        data(doPost("/api/admin/packages/" + pkg + "/reject", admin, Map.of("comment", "해설 보완")));
        // 반려되면 수정 후 다시 요청
        data(doPost("/api/admin/packages/" + pkg + "/materials", admin, Map.of("title", "보충", "bodyMd", "b", "source", "s")));
        data(doPost("/api/admin/packages/" + pkg + "/submit", admin, Map.of()));
        JsonNode approved = data(doPost("/api/admin/packages/" + pkg + "/approve", admin, Map.of()));
        assertThat(approved.path("schedulable").asBoolean()).isTrue();
        assertThat(approved.path("isCurrentApproved").asBoolean()).isTrue();

        // 승인본은 직접 수정할 수 없고 새 버전으로 고친다
        doPost("/api/admin/packages/" + pkg + "/materials", admin, Map.of("title", "t", "bodyMd", "b", "source", "s"))
                .andExpect(status().isConflict());
        JsonNode v2 = data(doPost("/api/admin/chapters/" + chapter + "/packages", admin, Map.of("copyFromPackageId", pkg)));
        long pkg2 = v2.path("packageInfo").path("packageId").asLong();
        assertThat(v2.path("packageInfo").path("version").asInt()).isEqualTo(2);
        assertThat(v2.path("packageInfo").path("completeness").asText()).isEqualTo("COMPLETE");
        assertThat(v2.path("materials").size()).isEqualTo(2);
        // 작성 중 버전이 있으면 또 만들 수 없다
        doPost("/api/admin/chapters/" + chapter + "/packages", admin, Map.of()).andExpect(status().isConflict());

        // 새 버전 승인 전까지 v1 이 현재 제공 버전
        JsonNode versions = data(doGet("/api/admin/chapters/" + chapter + "/packages", admin));
        assertThat(versions.get(1).path("isCurrentApproved").asBoolean()).isTrue();
        fx.approve(pkg2);
        versions = data(doGet("/api/admin/chapters/" + chapter + "/packages", admin));
        assertThat(versions.get(0).path("isCurrentApproved").asBoolean()).isTrue();
        assertThat(versions.get(1).path("isCurrentApproved").asBoolean()).isFalse();

        // 사용 중지·재개
        data(doPost("/api/admin/packages/" + pkg2 + "/suspend", admin, Map.of("comment", "오류 발견")));
        doPost("/api/admin/packages/" + pkg2 + "/suspend", admin, Map.of()).andExpect(status().isConflict());
        data(doPost("/api/admin/packages/" + pkg2 + "/resume", admin, Map.of()));

        JsonNode history = data(doGet("/api/admin/packages/" + pkg2 + "/reviews", admin));
        List<String> actions = new ArrayList<>();
        history.forEach(h -> actions.add(h.path("action").asText()));
        assertThat(actions).containsExactly("RESUME", "SUSPEND", "APPROVE", "SUBMIT");
        Integer audits = jdbc.queryForObject("SELECT COUNT(*) FROM AUDIT_LOG WHERE TARGET_TYPE = 'CONTENT_PACKAGE' AND TARGET_ID = ?",
                Integer.class, pkg2);
        assertThat(audits).isEqualTo(3);
    }

    @Test
    void 학습_정보_목록_상태_필터() throws Exception {
        long subject = fx.subject("HIGH_1");
        long done = fx.chapter(subject, null, "승인 챕터");
        fx.approvedPackage(done);
        long draft = fx.chapter(subject, null, "작성 중 챕터");
        fx.newPackage(draft);
        fx.chapter(subject, null, "빈 챕터");

        JsonNode all = data(doGet("/api/admin/contents?subjectId=" + subject, admin));
        assertThat(all.path("totalCount").asInt()).isEqualTo(3);
        JsonNode approved = data(doGet("/api/admin/contents?subjectId=" + subject + "&status=APPROVED", admin));
        assertThat(approved.path("items").size()).isEqualTo(1);
        assertThat(approved.path("items").get(0).path("schedulable").asBoolean()).isTrue();
        assertThat(approved.path("items").get(0).path("basicCount").asInt()).isEqualTo(5);
        assertThat(data(doGet("/api/admin/contents?subjectId=" + subject + "&status=INCOMPLETE", admin)).path("totalCount").asInt()).isEqualTo(1);
        assertThat(data(doGet("/api/admin/contents?subjectId=" + subject + "&status=NONE", admin)).path("totalCount").asInt()).isEqualTo(1);
    }

    @Test
    void 이미지_업로드와_미리보기() throws Exception {
        long pkg = fx.newPackage(fx.chapter(fx.subject("MIDDLE_1"), null, "c"));
        long material = data(doPost("/api/admin/packages/" + pkg + "/materials", admin,
                Map.of("title", "그림 자료", "bodyMd", "본문", "source", "자체"))).path("materialId").asLong();
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0, 1, 2, 3};
        JsonNode uploaded = data(mvc.perform(multipart("/api/admin/files")
                .file(new MockMultipartFile("file", "a.png", "image/png", png))
                .param("ownerType", "MATERIAL").param("ownerId", Long.toString(material)).param("altText", "그래프")
                .header("Authorization", "Bearer " + admin)));
        String url = uploaded.path("url").asText();
        assertThat(url).startsWith("/api/public/files/").endsWith(".png");
        doGet(url, null).andExpect(status().isOk());

        mvc.perform(multipart("/api/admin/files")
                        .file(new MockMultipartFile("file", "a.png", "image/png", "not an image".getBytes()))
                        .param("ownerType", "MATERIAL").param("ownerId", Long.toString(material))
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isBadRequest());
        doGet("/api/public/files/../../pom.xml", null).andExpect(status().is4xxClientError());

        JsonNode preview = data(doGet("/api/admin/packages/" + pkg + "/preview", admin));
        assertThat(preview.path("materials").get(0).path("attachments").get(0).path("altText").asText()).isEqualTo("그래프");
    }

    @Test
    void 관리자가_아니면_콘텐츠_API를_쓸_수_없다() throws Exception {
        String email = uniqueEmail("stu");
        createStudent(email, "MIDDLE_2", "ACTIVE");
        doGet("/api/admin/subjects", login(email)).andExpect(status().isForbidden());
    }
}
