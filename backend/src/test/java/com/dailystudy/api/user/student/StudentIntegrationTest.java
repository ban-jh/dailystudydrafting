package com.dailystudy.api.user.student;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dailystudy.api.support.ContentFixture;
import com.dailystudy.api.support.IntegrationTest;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import tools.jackson.databind.JsonNode;

/** 관리자 게시 → 학생 오늘의 학습 → 챕터 학습·기초 확인 → 문제 풀이·제출 → 결과 (20_개발진행순서 6·7단계 완료 기준) */
class StudentIntegrationTest extends IntegrationTest {

    static final String GRADE = "MIDDLE_3";
    static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Seoul"));

    String admin;
    ContentFixture fx;
    long subject;
    long tb1;
    long tb2;
    long chapterTb1;
    long chapterTb2;
    long common;

    @BeforeEach
    void setUp() throws Exception {
        admin = newAdminToken();
        fx = new ContentFixture(this, admin);
        subject = fx.subject(GRADE);
        tb1 = fx.textbook(subject, "천재");
        tb2 = fx.textbook(subject, "동아");
        chapterTb1 = fx.chapter(subject, tb1, "천재 1. 소인수분해");
        chapterTb2 = fx.chapter(subject, tb2, "동아 1. 소인수분해");
        common = fx.chapter(subject, null, "공통 정리");
        for (long c : new long[] {chapterTb1, chapterTb2, common}) {
            fx.approvedPackage(c);
        }
        fx.publishOn(TODAY, GRADE, chapterTb1, chapterTb2, common);
    }

    private String newStudent() throws Exception {
        String email = uniqueEmail("st");
        createStudent(email, GRADE, "ACTIVE");
        return login(email);
    }

    private void registerCourse(String token, long textbookId) throws Exception {
        data(doPut("/api/user/student/courses", token, List.of(Map.of("subjectId", subject, "textbookId", textbookId))));
    }

    private List<Long> todayChapters(String token) throws Exception {
        List<Long> ids = new ArrayList<>();
        data(doGet("/api/user/student/today", token)).path("items").forEach(i -> {
            if (i.path("subjectId").asLong() == subject) ids.add(i.path("chapterId").asLong());
        });
        return ids;
    }

    /** 문항별 정답(객관식은 isCorrect 선택지, 단답형은 answerText)을 관리자 상세에서 얻는다. */
    private List<Map<String, Object>> answers(long chapterId, String set, int wrongCount) throws Exception {
        long packageId = data(doGet("/api/admin/chapters/" + chapterId + "/packages", admin)).get(0).path("packageId").asLong();
        List<Map<String, Object>> result = new ArrayList<>();
        int wrong = 0;
        for (JsonNode q : fx.detail(packageId).path("questions")) {
            if (!q.path("questionSet").asText().equals(set)) continue;
            Map<String, Object> a = new HashMap<>();
            a.put("questionId", q.path("questionId").asLong());
            boolean makeWrong = wrong < wrongCount;
            if (q.path("questionType").asText().equals("SHORT_ANSWER")) {
                a.put("answerText", makeWrong ? "틀린답" : " 7 ");
            } else {
                for (JsonNode c : q.path("choices")) {
                    if (c.path("isCorrect").asBoolean() != makeWrong) {
                        a.put("choiceId", c.path("choiceId").asLong());
                        break;
                    }
                }
            }
            if (makeWrong) wrong++;
            result.add(a);
        }
        return result;
    }

    private JsonNode submit(String token, long chapterId, String set, List<Map<String, Object>> answers, Long itemId,
            String key) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("set", set);
        body.put("answers", answers);
        if (itemId != null) body.put("scheduleItemId", itemId);
        return body(mvc.perform(post("/api/user/student/chapters/" + chapterId + "/attempts")
                .header("Authorization", "Bearer " + token).header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))));
    }

    @Test
    void 수강_과목_교과서에_맞는_오늘의_학습만_보이고_풀이까지_이어진다() throws Exception {
        String token = newStudent();
        assertThat(data(doGet("/api/user/student/today", token)).path("state").asText()).isEqualTo("NO_COURSE");

        JsonNode options = data(doGet("/api/user/student/course-options", token));
        assertThat(options.toString()).contains("천재").contains("동아");
        doPut("/api/user/student/courses", token, List.of(Map.of("subjectId", subject))).andExpect(status().isBadRequest());
        registerCourse(token, tb1);

        assertThat(todayChapters(token)).containsExactly(chapterTb1, common);
        JsonNode firstItem = data(doGet("/api/user/student/today", token)).path("items").get(0);
        assertThat(firstItem.path("materialCount").asInt()).isEqualTo(1);
        assertThat(firstItem.path("questionCount").asInt()).isEqualTo(9);

        // 챕터 학습: 정답·해설 없이 내려온다
        long itemId = fx.itemId(TODAY, GRADE, chapterTb1);
        JsonNode chapter = data(doGet("/api/user/student/chapters/" + chapterTb1 + "?item=" + itemId, token));
        assertThat(chapter.path("materials").size()).isEqualTo(1);
        JsonNode check = chapter.path("checkQuestions").get(0);
        assertThat(check.has("explanationMd")).isFalse();
        assertThat(check.has("answerText")).isFalse();
        assertThat(check.path("choices").get(0).has("isCorrect")).isFalse();

        // 다른 교과서 챕터는 열 수 없다
        doGet("/api/user/student/chapters/" + chapterTb2, token).andExpect(status().isNotFound());

        // 기초 확인: 즉시 채점, 기록 저장
        JsonNode checked = data(doPost("/api/user/student/chapters/" + chapterTb1 + "/check-answers", token,
                Map.of("answers", answers(chapterTb1, "CHECK", 1))));
        assertThat(checked.get(0).path("correct").asBoolean()).isFalse();
        assertThat(checked.get(0).path("explanationMd").asText()).isNotBlank();

        // 기본 문제: 정답·해설 없는 문항 목록
        JsonNode questions = data(doGet("/api/user/student/chapters/" + chapterTb1 + "/questions?set=BASIC", token));
        assertThat(questions.path("questions").size()).isEqualTo(5);
        assertThat(questions.path("countByType").path("SHORT_ANSWER").asInt()).isEqualTo(1);
        assertThat(questions.toString()).doesNotContain("isCorrect").doesNotContain("explanationMd");

        // 5문항 중 2개 오답 → 60점, 같은 키로 다시 보내면 1건만
        String key = UUID.randomUUID().toString();
        JsonNode result = submit(token, chapterTb1, "BASIC", answers(chapterTb1, "BASIC", 2), itemId, key).path("data");
        assertThat(result.path("score").asInt()).isEqualTo(60);
        assertThat(result.path("correctCount").asInt()).isEqualTo(3);
        JsonNode again = submit(token, chapterTb1, "BASIC", answers(chapterTb1, "BASIC", 0), itemId, key).path("data");
        assertThat(again.path("attemptId").asLong()).isEqualTo(result.path("attemptId").asLong());
        assertThat(again.path("duplicated").asBoolean()).isTrue();

        // 홈에서 시작한 기본 세트를 제출했으므로 완료
        JsonNode today = data(doGet("/api/user/student/today", token));
        for (JsonNode i : today.path("items")) {
            if (i.path("chapterId").asLong() == chapterTb1) assertThat(i.path("completed").asBoolean()).isTrue();
            if (i.path("chapterId").asLong() == common) assertThat(i.path("completed").asBoolean()).isFalse();
        }

        // 미응답은 오답: 심화 3문항 중 1개만 답 → 33점
        List<Map<String, Object>> partial = answers(chapterTb1, "ADVANCED", 0).subList(0, 1);
        JsonNode adv = submit(token, chapterTb1, "ADVANCED", partial, null, UUID.randomUUID().toString()).path("data");
        assertThat(adv.path("score").asInt()).isEqualTo(33);

        // 결과 목록과 상세(제출 당시 문항·정답·해설)
        JsonNode list = data(doGet("/api/user/student/attempts", token));
        assertThat(list.path("totalCount").asInt()).isEqualTo(2);
        long attemptId = result.path("attemptId").asLong();
        JsonNode detail = data(doGet("/api/user/student/attempts/" + attemptId, token));
        assertThat(detail.path("questions").size()).isEqualTo(5);
        assertThat(detail.path("questions").get(0).path("explanationMd").asText()).isNotBlank();
        assertThat(detail.path("version").asInt()).isEqualTo(1);

        // 다른 학생은 이 결과를 볼 수 없다
        doGet("/api/user/student/attempts/" + attemptId, newStudent()).andExpect(status().isNotFound());
        // Idempotency-Key 없이는 제출할 수 없다
        doPost("/api/user/student/chapters/" + chapterTb1 + "/attempts", token,
                Map.of("set", "BASIC", "answers", List.of())).andExpect(status().isBadRequest());
    }

    @Test
    void 사용_중지와_게시_취소는_학생_화면에서_바로_사라진다() throws Exception {
        String token = newStudent();
        registerCourse(token, tb2);
        assertThat(todayChapters(token)).containsExactly(chapterTb2, common);

        long commonPackage = data(doGet("/api/admin/chapters/" + common + "/packages", admin)).get(0).path("packageId").asLong();
        data(doPost("/api/admin/packages/" + commonPackage + "/suspend", admin, Map.of()));
        assertThat(todayChapters(token)).containsExactly(chapterTb2);
        doGet("/api/user/student/chapters/" + common, token).andExpect(status().isNotFound());
        data(doPost("/api/admin/packages/" + commonPackage + "/resume", admin, Map.of()));
        assertThat(todayChapters(token)).containsExactly(chapterTb2, common);
    }

    @Test
    void 풀던_중_새_버전이_승인되면_제출을_막는다() throws Exception {
        String token = newStudent();
        registerCourse(token, tb1);
        JsonNode questions = data(doGet("/api/user/student/chapters/" + common + "/questions?set=BASIC", token));
        long oldPackage = questions.path("packageId").asLong();

        JsonNode v2 = data(doPost("/api/admin/chapters/" + common + "/packages", admin, Map.of("copyFromPackageId", oldPackage)));
        fx.approve(v2.path("packageInfo").path("packageId").asLong());

        Map<String, Object> body = new HashMap<>(Map.of("set", "BASIC", "packageId", oldPackage, "answers", List.of()));
        JsonNode res = body(mvc.perform(post("/api/user/student/chapters/" + common + "/attempts")
                .header("Authorization", "Bearer " + token).header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))));
        assertThat(res.path("error").asText()).isEqualTo("INVALID_STATE");
    }

    @Test
    void 과목_챕터_선택은_공개된_챕터만() throws Exception {
        String token = newStudent();
        registerCourse(token, tb1);
        long unpublished = fx.chapter(subject, tb1, "아직 편성 안 됨");
        fx.approvedPackage(unpublished);

        JsonNode subjects = data(doGet("/api/user/student/subjects", token));
        assertThat(subjects.get(0).path("textbookName").asText()).isEqualTo("천재 수학");
        JsonNode chapters = data(doGet("/api/user/student/subjects/" + subject + "/chapters", token));
        List<Long> ids = new ArrayList<>();
        chapters.forEach(c -> ids.add(c.path("chapterId").asLong()));
        assertThat(ids).containsExactlyInAnyOrder(chapterTb1, common);
        doGet("/api/user/student/chapters/" + unpublished, token).andExpect(status().isNotFound());

        long notMine = fx.subject(GRADE);
        doGet("/api/user/student/subjects/" + notMine + "/chapters", token).andExpect(status().isNotFound());
    }

    @Test
    void 동의_대기_학생은_학습_API를_쓸_수_없고_학생_정보는_쓸_수_있다() throws Exception {
        String email = uniqueEmail("young");
        createStudent(email, GRADE, "CONSENT_PENDING");
        String token = login(email);
        doGet("/api/user/student/today", token).andExpect(jsonPath("$.data.state").value("CONSENT_PENDING"));
        doGet("/api/user/student/subjects", token)
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.error").value("CONSENT_REQUIRED"));
        doGet("/api/user/student/profile", token).andExpect(status().isOk());
        data(doPost("/api/user/student/link-code", token, Map.of()));
        registerCourse(token, tb1);
    }

    @Test
    void 학년을_바꾸면_수강_과목과_다른_학년_조정이_정리된다() throws Exception {
        String token = newStudent();
        registerCourse(token, tb1);
        long item = fx.itemId(TODAY, GRADE, chapterTb1);
        data(doPut("/api/user/student/schedule-items/" + item + "/move", token, Map.of("movedDate", TODAY.plusDays(1).toString())));

        JsonNode updated = data(doPut("/api/user/student/profile", token,
                Map.of("name", "새이름", "schoolName", "새중학교", "schoolLevel", "HIGH", "grade", "HIGH_1")));
        assertThat(updated.path("courseResetRequired").asBoolean()).isTrue();
        assertThat(updated.path("profile").path("grade").asText()).isEqualTo("HIGH_1");
        assertThat(data(doGet("/api/user/student/courses", token)).size()).isZero();
        assertThat(data(doGet("/api/user/student/today", token)).path("state").asText()).isEqualTo("NO_COURSE");
        Integer overrides = jdbc.queryForObject("SELECT COUNT(*) FROM SCHEDULE_OVERRIDE WHERE SCHEDULE_ITEM_ID = ?", Integer.class, item);
        assertThat(overrides).isZero();
    }

    @Test
    void 학습일을_옮기면_원래_날짜에서_빠지고_옮긴_날짜에_나온다() throws Exception {
        String token = newStudent();
        registerCourse(token, tb1);
        long item = fx.itemId(TODAY, GRADE, chapterTb1);
        LocalDate tomorrow = TODAY.plusDays(1);

        JsonNode moved = data(doPut("/api/user/student/schedule-items/" + item + "/move", token,
                Map.of("movedDate", tomorrow.toString())));
        assertThat(moved.path("moved").asBoolean()).isTrue();
        assertThat(todayChapters(token)).containsExactly(common);

        JsonNode calendar = data(doGet("/api/user/student/calendar?month=" + tomorrow.toString().substring(0, 7), token));
        boolean found = false;
        for (JsonNode i : calendar.path("items")) {
            if (i.path("scheduleItemId").asLong() == item) {
                assertThat(i.path("date").asText()).isEqualTo(tomorrow.toString());
                found = true;
            }
        }
        assertThat(found).isTrue();
        // 관리자 스케줄은 바뀌지 않는다
        assertThat(data(doGet("/api/admin/schedules/" + TODAY + "?grade=" + GRADE, admin)).path("items").toString())
                .contains("\"chapterId\":" + chapterTb1);

        data(doDelete("/api/user/student/schedule-items/" + item + "/move", token));
        assertThat(todayChapters(token)).containsExactly(chapterTb1, common);

        doPut("/api/user/student/schedule-items/" + item + "/move", token, Map.of("movedDate", TODAY.minusDays(1).toString()))
                .andExpect(status().isBadRequest());

        // 10일 전 항목은 옮길 수 없다
        LocalDate old = TODAY.minusDays(10);
        long oldChapter = fx.chapter(subject, tb1, "지난 단원");
        fx.approvedPackage(oldChapter);
        fx.publishOn(old, GRADE, oldChapter);
        long oldItem = fx.itemId(old, GRADE, oldChapter);
        doPut("/api/user/student/schedule-items/" + oldItem + "/move", token, Map.of("movedDate", tomorrow.toString()))
                .andExpect(status().isConflict());
    }

    @Test
    void 학생_일정_등록_수정_삭제와_오늘_안내() throws Exception {
        String token = newStudent();
        registerCourse(token, tb1);
        JsonNode vacation = data(doPost("/api/user/student/events", token, Map.of("eventType", "VACATION", "title", "겨울방학",
                "startDate", TODAY.minusDays(1).toString(), "endDate", TODAY.plusDays(30).toString())));
        JsonNode today = data(doGet("/api/user/student/today", token));
        assertThat(today.path("events").get(0).path("title").asText()).isEqualTo("겨울방학");
        // 방학에도 배정 학습은 그대로 나온다
        assertThat(today.path("items").size()).isGreaterThanOrEqualTo(2);

        long eventId = vacation.path("eventId").asLong();
        doPost("/api/user/student/events", token, Map.of("eventType", "VACATION", "title", "x",
                "startDate", TODAY.toString(), "endDate", TODAY.toString(), "subjectIds", List.of(subject)))
                .andExpect(status().isBadRequest());
        JsonNode exam = data(doPost("/api/user/student/events", token, Map.of("eventType", "MIDTERM", "title", "중간고사",
                "startDate", TODAY.plusDays(40).toString(), "endDate", TODAY.plusDays(42).toString(), "subjectIds", List.of(subject))));
        assertThat(exam.path("subjectIds").get(0).asLong()).isEqualTo(subject);

        data(doPut("/api/user/student/events/" + eventId, token, Map.of("eventType", "SCHOOL_HOLIDAY", "title", "재량휴업",
                "startDate", TODAY.toString(), "endDate", TODAY.toString())));
        data(doDelete("/api/user/student/events/" + eventId, token));
        doDelete("/api/user/student/events/" + eventId, token).andExpect(status().isNotFound());
        // 다른 학생 일정은 지울 수 없다
        doDelete("/api/user/student/events/" + exam.path("eventId").asLong(), newStudent()).andExpect(status().isNotFound());
    }
}
