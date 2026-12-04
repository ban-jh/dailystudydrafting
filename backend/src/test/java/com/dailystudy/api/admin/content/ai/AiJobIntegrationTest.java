package com.dailystudy.api.admin.content.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dailystudy.api.admin.content.ai.AiContentClient.GeneratedChoice;
import com.dailystudy.api.admin.content.ai.AiContentClient.GeneratedContent;
import com.dailystudy.api.admin.content.ai.AiContentClient.GeneratedMaterial;
import com.dailystudy.api.admin.content.ai.AiContentClient.GeneratedQuestion;
import com.dailystudy.api.support.ContentFixture;
import com.dailystudy.api.support.IntegrationTest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.JsonNode;

/** AI 생성 요청 → DRAFT 저장 → 같은 검수 절차, 실패해도 기존 콘텐츠 유지 (20_개발진행순서 9단계 완료 기준) */
class AiJobIntegrationTest extends IntegrationTest {

    @MockitoBean
    AiContentClient ai;

    @Autowired
    AiJobService service;

    String admin;
    ContentFixture fx;

    @BeforeEach
    void setUp() throws Exception {
        admin = newAdminToken();
        fx = new ContentFixture(this, admin);
        when(ai.modelName()).thenReturn("test-model");
        // 다른 테스트가 남긴 대기 작업을 비운다
        jdbc.update("UPDATE AI_GENERATION_JOB SET STATUS = 'FAILED' WHERE STATUS IN ('QUEUED', 'GENERATING')");
    }

    static GeneratedQuestion mc(String set, String body) {
        return new GeneratedQuestion(set, "MULTIPLE_CHOICE", body,
                List.of(new GeneratedChoice("정답 보기", true), new GeneratedChoice("오답 보기 1", false),
                        new GeneratedChoice("오답 보기 2", false), new GeneratedChoice("오답 보기 3", false)), "", body + " 해설");
    }

    static GeneratedContent content(int check, int basic, int advanced) {
        List<GeneratedQuestion> qs = new ArrayList<>();
        for (int i = 0; i < check; i++) qs.add(mc("CHECK", "확인 " + i));
        for (int i = 0; i < basic - 1; i++) qs.add(mc("BASIC", "기본 " + i));
        qs.add(new GeneratedQuestion("BASIC", "SHORT_ANSWER", "2x=6 일 때 x 는?", List.of(), "3", "양변을 2로 나눈다."));
        for (int i = 0; i < advanced; i++) qs.add(mc("ADVANCED", "심화 " + i));
        return new GeneratedContent(List.of(new GeneratedMaterial("일차방정식의 풀이", "# 풀이\n$2x=6$")), qs);
    }

    @Test
    void 생성_결과는_DRAFT_로_저장되고_검수를_거쳐야_편성된다() throws Exception {
        long chapter = fx.chapter(fx.subject("MIDDLE_1"), null, "일차방정식");
        when(ai.generate(any())).thenReturn(new AiContentClient.Result(content(1, 5, 3), "test-model"));

        JsonNode job = data(doPost("/api/admin/chapters/" + chapter + "/ai-jobs", admin, Map.of("scopeMemo", "등식의 성질까지")));
        assertThat(job.path("status").asText()).isEqualTo("QUEUED");
        assertThat(job.path("promptVersion").asText()).isEqualTo("v1");
        doPost("/api/admin/chapters/" + chapter + "/ai-jobs", admin, Map.of()).andExpect(status().isConflict());

        assertThat(service.processNext()).isTrue();
        JsonNode done = data(doGet("/api/admin/ai-jobs/" + job.path("jobId").asLong(), admin));
        assertThat(done.path("status").asText()).isEqualTo("GENERATED");
        assertThat(done.path("modelName").asText()).isEqualTo("test-model");
        long packageId = done.path("resultPackageId").asLong();

        JsonNode detail = fx.detail(packageId);
        assertThat(detail.path("packageInfo").path("sourceType").asText()).isEqualTo("AI");
        assertThat(detail.path("packageInfo").path("reviewStatus").asText()).isEqualTo("DRAFT");
        assertThat(detail.path("packageInfo").path("completeness").asText()).isEqualTo("COMPLETE");
        assertThat(detail.path("materials").get(0).path("source").asText()).contains("AI 생성");
        // 승인 전에는 편성할 수 없다
        assertThat(data(doGet("/api/admin/schedulable-contents?grade=MIDDLE_1&keyword=일차방정식", admin)).toString())
                .doesNotContain("\"chapterId\":" + chapter + ",");
        fx.approve(packageId);
        assertThat(data(doGet("/api/admin/contents?status=SCHEDULABLE&keyword=일차방정식", admin)).toString())
                .contains("\"chapterId\":" + chapter + ",");

        JsonNode list = data(doGet("/api/admin/ai-jobs?chapterId=" + chapter, admin));
        assertThat(list.path("totalCount").asInt()).isEqualTo(1);
    }

    @Test
    void 실패하면_오류를_기록하고_기존_승인_콘텐츠는_그대로_재시도할_수_있다() throws Exception {
        long chapter = fx.chapter(fx.subject("MIDDLE_1"), null, "비례식");
        long approved = fx.approvedPackage(chapter);
        when(ai.generate(any())).thenThrow(new AiContentClient.GenerationException("AI 서버에 연결하지 못했습니다."));

        long jobId = data(doPost("/api/admin/chapters/" + chapter + "/ai-jobs", admin, Map.of())).path("jobId").asLong();
        service.processNext();
        JsonNode failed = data(doGet("/api/admin/ai-jobs/" + jobId, admin));
        assertThat(failed.path("status").asText()).isEqualTo("FAILED");
        assertThat(failed.path("errorMessage").asText()).contains("연결하지 못했습니다");
        JsonNode versions = data(doGet("/api/admin/chapters/" + chapter + "/packages", admin));
        assertThat(versions.size()).isEqualTo(1);
        assertThat(versions.get(0).path("packageId").asLong()).isEqualTo(approved);
        assertThat(versions.get(0).path("isCurrentApproved").asBoolean()).isTrue();

        doPost("/api/admin/ai-jobs/" + jobId + "/retry", admin, Map.of()).andExpect(status().isOk());
        assertThat(data(doGet("/api/admin/ai-jobs?chapterId=" + chapter + "&status=QUEUED", admin)).path("totalCount").asInt())
                .isEqualTo(1);
        doPost("/api/admin/ai-jobs/" + jobId + "/retry", admin, Map.of()).andExpect(status().isConflict());
    }

    @Test
    void 요청과_다른_출력은_실패로_처리한다() throws Exception {
        long chapter = fx.chapter(fx.subject("MIDDLE_1"), null, "좌표");
        when(ai.generate(any())).thenReturn(new AiContentClient.Result(content(1, 2, 3), "test-model"));
        long jobId = data(doPost("/api/admin/chapters/" + chapter + "/ai-jobs", admin, Map.of())).path("jobId").asLong();
        service.processNext();
        JsonNode failed = data(doGet("/api/admin/ai-jobs/" + jobId, admin));
        assertThat(failed.path("status").asText()).isEqualTo("FAILED");
        assertThat(failed.path("errorMessage").asText()).contains("BASIC 문항 수");
        assertThat(data(doGet("/api/admin/chapters/" + chapter + "/packages", admin)).size()).isZero();
    }

    @Test
    void 작성_중_버전이_있으면_요청할_수_없고_수량_한도를_넘으면_거부() throws Exception {
        long chapter = fx.chapter(fx.subject("MIDDLE_1"), null, "함수");
        fx.newPackage(chapter);
        doPost("/api/admin/chapters/" + chapter + "/ai-jobs", admin, Map.of()).andExpect(status().isConflict());
        long other = fx.chapter(fx.subject("MIDDLE_1"), null, "함수2");
        doPost("/api/admin/chapters/" + other + "/ai-jobs", admin, Map.of("basicCount", 50)).andExpect(status().isBadRequest());
    }

    @Test
    void 출력_검증_규칙() {
        var params = new AiJobService.JobParams(1, 1, 5, 3, null);
        AiJobService.validate(content(1, 5, 3), params);
        GeneratedContent twoCorrect = new GeneratedContent(List.of(new GeneratedMaterial("t", "b")), new ArrayList<>(content(1, 5, 3).questions()));
        twoCorrect.questions().set(0, new GeneratedQuestion("CHECK", "MULTIPLE_CHOICE", "q",
                List.of(new GeneratedChoice("a", true), new GeneratedChoice("b", true)), "", "e"));
        assertThatThrownBy(() -> AiJobService.validate(twoCorrect, params)).hasMessageContaining("정답 선택지");
    }

    @Test
    void API_키가_없으면_호출하지_않고_실패_메시지를_준다() {
        ClaudeContentClient client = new ClaudeContentClient("", "https://api.anthropic.com", "claude-opus-5-5", 60, 1);
        assertThatThrownBy(() -> client.generate(new AiContentClient.Request("수학", "MIDDLE_1", "c", null, null, 1, 1, 5, 3)))
                .isInstanceOf(AiContentClient.GenerationException.class).hasMessageContaining("AI_API_KEY");
        assertThat(ClaudeContentClient.userMessage(new AiContentClient.Request("수학", "MIDDLE_1", "c", null, "memo", 1, 1, 5, 3)))
                .contains("기본 문제(questionSet=BASIC): 5문항").contains("memo").doesNotContain("null");
        // 구조화 출력 스키마가 레코드에서 만들어지고 SDK 로컬 검증을 통과한다
        var params = client.buildParams(new AiContentClient.Request("수학", "MIDDLE_1", "c", null, null, 1, 1, 5, 3));
        assertThat(params.rawParams().model().asString()).contains("claude-opus-5-5");
        assertThat(params.rawParams().outputConfig()).isPresent();
    }
}
