package com.dailystudy.api.admin.schedule;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dailystudy.api.support.ContentFixture;
import com.dailystudy.api.support.IntegrationTest;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class ScheduleIntegrationTest extends IntegrationTest {

    static final String GRADE = "HIGH_2";

    String admin;
    ContentFixture fx;
    LocalDate date;

    @BeforeEach
    void setUp() throws Exception {
        admin = newAdminToken();
        fx = new ContentFixture(this, admin);
        // 다른 테스트와 겹치지 않는 미래 날짜
        date = LocalDate.now().plusDays(300 + ThreadLocalRandom.current().nextInt(3000));
    }

    @Test
    void 미승인_콘텐츠는_편성할_수_없고_승인_콘텐츠만_게시된다() throws Exception {
        long subject = fx.subject(GRADE);
        long approved = fx.chapter(subject, null, "승인 챕터");
        fx.approvedPackage(approved);
        long draft = fx.chapter(subject, null, "작성 중");
        fx.newPackage(draft);

        doPut("/api/admin/schedules/" + date, admin, Map.of("grade", GRADE, "chapterIds", List.of(approved, draft)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("INVALID_STATE"))
                .andExpect(jsonPath("$.data[0]").value(draft));

        // 다른 학년 챕터도 거부
        long otherGrade = fx.chapter(fx.subject("HIGH_3"), null, "고3");
        fx.approvedPackage(otherGrade);
        doPut("/api/admin/schedules/" + date, admin, Map.of("grade", GRADE, "chapterIds", List.of(otherGrade)))
                .andExpect(status().isConflict());

        JsonNode saved = data(doPut("/api/admin/schedules/" + date, admin,
                Map.of("grade", GRADE, "publishTime", "07:30", "chapterIds", List.of(approved))));
        assertThat(saved.path("status").asText()).isEqualTo("DRAFT");
        assertThat(saved.path("publishTime").asText()).startsWith("07:30");
        long dayId = saved.path("scheduleDayId").asLong();

        JsonNode published = data(doPost("/api/admin/schedules/" + dayId + "/publish", admin, Map.of()));
        assertThat(published.path("status").asText()).isEqualTo("PUBLISHED");
        doPost("/api/admin/schedules/" + dayId + "/publish", admin, Map.of()).andExpect(status().isConflict());

        // 게시 후 콘텐츠가 사용 중지되면 다시 게시·저장할 때 거부된다
        JsonNode month = data(doGet("/api/admin/schedules?month=" + date.toString().substring(0, 7) + "&grade=" + GRADE, admin));
        assertThat(month.path("days").toString()).contains(date.toString());

        data(doPost("/api/admin/schedules/" + dayId + "/cancel", admin, Map.of()));
        doPost("/api/admin/schedules/" + dayId + "/cancel", admin, Map.of()).andExpect(status().isConflict());

        Integer audits = jdbc.queryForObject(
                "SELECT COUNT(*) FROM AUDIT_LOG WHERE TARGET_TYPE = 'SCHEDULE_DAY' AND TARGET_ID = ? AND ACTION IN ('SCHEDULE_PUBLISH','SCHEDULE_CANCEL')",
                Integer.class, dayId);
        assertThat(audits).isEqualTo(2);
    }

    @Test
    void 한_날짜에_교과서가_다른_챕터를_함께_편성하고_교과서별로_미리본다() throws Exception {
        long subject = fx.subject(GRADE);
        long tb1 = fx.textbook(subject, "미래엔");
        long tb2 = fx.textbook(subject, "비상");
        long c1 = fx.chapter(subject, tb1, "미래엔 1단원");
        long c2 = fx.chapter(subject, tb2, "비상 1단원");
        long common = fx.chapter(subject, null, "공통");
        for (long c : new long[] {c1, c2, common}) {
            fx.approvedPackage(c);
        }

        JsonNode schedulable = data(doGet("/api/admin/schedulable-contents?grade=" + GRADE + "&subjectId=" + subject
                + "&textbookId=" + tb1, admin));
        assertThat(schedulable.size()).isEqualTo(2);

        long dayId = data(doPut("/api/admin/schedules/" + date, admin,
                Map.of("grade", GRADE, "chapterIds", List.of(c1, c2, common)))).path("scheduleDayId").asLong();
        JsonNode p1 = data(doGet("/api/admin/schedules/" + dayId + "/preview?textbookIds=" + tb1, admin));
        assertThat(p1.path("itemCount").asInt()).isEqualTo(2);
        JsonNode p2 = data(doGet("/api/admin/schedules/" + dayId + "/preview?textbookIds=" + tb1 + "," + tb2, admin));
        assertThat(p2.path("itemCount").asInt()).isEqualTo(3);
        JsonNode none = data(doGet("/api/admin/schedules/" + dayId + "/preview", admin));
        assertThat(none.path("itemCount").asInt()).isEqualTo(1);

        // 순서 변경과 항목 빼기
        JsonNode reordered = data(doPut("/api/admin/schedules/" + date, admin,
                Map.of("grade", GRADE, "chapterIds", List.of(common, c1))));
        assertThat(reordered.path("items").get(0).path("chapterId").asLong()).isEqualTo(common);
        assertThat(reordered.path("items").size()).isEqualTo(2);

        doPut("/api/admin/schedules/" + date, admin, Map.of("grade", GRADE, "chapterIds", List.of(c1, c1)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void 빈_날은_게시할_수_없고_공휴일이_달력에_표시된다() throws Exception {
        long dayId = data(doPut("/api/admin/schedules/" + date, admin, Map.of("grade", GRADE, "chapterIds", List.of())))
                .path("scheduleDayId").asLong();
        doPost("/api/admin/schedules/" + dayId + "/publish", admin, Map.of()).andExpect(status().isConflict());

        JsonNode month = data(doGet("/api/admin/schedules?month=2026-10&grade=" + GRADE, admin));
        assertThat(month.path("holidays").toString()).contains("한글날");
        doGet("/api/admin/schedules?month=2026-13&grade=" + GRADE, admin).andExpect(status().isBadRequest());
    }
}
