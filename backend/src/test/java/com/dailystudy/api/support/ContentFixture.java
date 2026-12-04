package com.dailystudy.api.support;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import tools.jackson.databind.JsonNode;

/** API 로 과목·교과서·챕터와 승인된 콘텐츠를 만든다. 통합 테스트 여러 곳에서 쓴다. */
public class ContentFixture {

    private final IntegrationTest t;
    private final String adminToken;

    public ContentFixture(IntegrationTest test, String adminToken) {
        this.t = test;
        this.adminToken = adminToken;
    }

    public long subject(String grade) throws Exception {
        String level = grade.substring(0, grade.indexOf('_'));
        return t.data(t.doPost("/api/admin/subjects", adminToken,
                Map.of("name", "수학-" + UUID.randomUUID().toString().substring(0, 6), "schoolLevel", level, "grade", grade)))
                .path("subjectId").asLong();
    }

    public long textbook(long subjectId, String publisher) throws Exception {
        return t.data(t.doPost("/api/admin/subjects/" + subjectId + "/textbooks", adminToken,
                Map.of("publisher", publisher, "name", publisher + " 수학"))).path("textbookId").asLong();
    }

    public long chapter(long subjectId, Long textbookId, String title) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("title", title);
        if (textbookId != null) {
            body.put("textbookId", textbookId);
        }
        return t.data(t.doPost("/api/admin/subjects/" + subjectId + "/chapters", adminToken, body)).path("chapterId").asLong();
    }

    public long newPackage(long chapterId) throws Exception {
        return t.data(t.doPost("/api/admin/chapters/" + chapterId + "/packages", adminToken, Map.of()))
                .path("packageInfo").path("packageId").asLong();
    }

    public static Map<String, Object> mcQuestion(String set, String body, int correctIndex) {
        List<Map<String, Object>> choices = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            choices.add(Map.of("bodyMd", body + " 보기 " + (i + 1), "isCorrect", i == correctIndex));
        }
        Map<String, Object> q = new HashMap<>();
        q.put("questionSet", set);
        q.put("questionType", "MULTIPLE_CHOICE");
        q.put("bodyMd", body);
        q.put("explanationMd", body + " 해설");
        q.put("source", "자체 제작");
        q.put("choices", choices);
        return q;
    }

    public static Map<String, Object> shortQuestion(String set, String body, String answer) {
        Map<String, Object> q = new HashMap<>();
        q.put("questionSet", set);
        q.put("questionType", "SHORT_ANSWER");
        q.put("bodyMd", body);
        q.put("answerText", answer);
        q.put("explanationMd", body + " 해설");
        q.put("source", "자체 제작");
        return q;
    }

    /** 필수 구성(자료 1, 기초 1, 기본 5, 심화 3)을 채운다. 객관식 정답은 첫 번째 보기, 마지막 기본 문항은 단답형(정답 "7"). */
    public void fill(long packageId) throws Exception {
        t.data(t.doPost("/api/admin/packages/" + packageId + "/materials", adminToken,
                Map.of("title", "핵심 정리", "bodyMd", "# 일차방정식\n$ax+b=0$", "source", "자체 제작")));
        t.data(t.doPost("/api/admin/packages/" + packageId + "/questions", adminToken, mcQuestion("CHECK", "확인 문제", 0)));
        for (int i = 1; i <= 4; i++) {
            t.data(t.doPost("/api/admin/packages/" + packageId + "/questions", adminToken, mcQuestion("BASIC", "기본 " + i, 0)));
        }
        t.data(t.doPost("/api/admin/packages/" + packageId + "/questions", adminToken, shortQuestion("BASIC", "기본 5", "7")));
        for (int i = 1; i <= 3; i++) {
            t.data(t.doPost("/api/admin/packages/" + packageId + "/questions", adminToken, mcQuestion("ADVANCED", "심화 " + i, 0)));
        }
    }

    public void approve(long packageId) throws Exception {
        t.data(t.doPost("/api/admin/packages/" + packageId + "/submit", adminToken, Map.of()));
        t.data(t.doPost("/api/admin/packages/" + packageId + "/approve", adminToken, Map.of()));
    }

    /** 챕터를 만들고 승인된 콘텐츠까지 준비한다. packageId 를 돌려준다. */
    public long approvedPackage(long chapterId) throws Exception {
        long packageId = newPackage(chapterId);
        fill(packageId);
        approve(packageId);
        return packageId;
    }

    public JsonNode detail(long packageId) throws Exception {
        return t.data(t.doGet("/api/admin/packages/" + packageId, adminToken));
    }

    /**
     * 그 날짜·학년 스케줄에 챕터를 더하고 게시한다(이미 있는 항목은 그대로 둔다: 다른 테스트와 같은 날을 함께 쓴다).
     * scheduleDayId 를 돌려준다.
     */
    public long publishOn(java.time.LocalDate date, String grade, long... chapterIds) throws Exception {
        JsonNode day = t.data(t.doGet("/api/admin/schedules/" + date + "?grade=" + grade, adminToken));
        List<Long> ids = new ArrayList<>();
        day.path("items").forEach(i -> ids.add(i.path("chapterId").asLong()));
        for (long id : chapterIds) {
            if (!ids.contains(id)) ids.add(id);
        }
        JsonNode res = t.body(t.doPut("/api/admin/schedules/" + date, adminToken,
                Map.of("grade", grade, "publishTime", "00:00", "chapterIds", ids)));
        if (!res.path("success").asBoolean() && res.path("data").isArray()) {
            // 다른 테스트가 넣은 항목이 그 뒤 사용 중지 등으로 편성 불가가 되었으면 빼고 다시 저장한다
            List<Long> requested = new ArrayList<>();
            for (long id : chapterIds) requested.add(id);
            res.path("data").forEach(bad -> {
                if (!requested.contains(bad.asLong())) ids.remove(Long.valueOf(bad.asLong()));
            });
            res = t.body(t.doPut("/api/admin/schedules/" + date, adminToken,
                    Map.of("grade", grade, "publishTime", "00:00", "chapterIds", ids)));
        }
        if (!res.path("success").asBoolean()) {
            throw new IllegalStateException("스케줄 저장 실패: " + res);
        }
        JsonNode saved = res.path("data");
        long dayId = saved.path("scheduleDayId").asLong();
        if (!"PUBLISHED".equals(saved.path("status").asText())) {
            t.data(t.doPost("/api/admin/schedules/" + dayId + "/publish", adminToken, Map.of()));
        }
        return dayId;
    }

    /** 스케줄 항목 ID(그 날짜·학년에서 챕터의 항목) */
    public long itemId(java.time.LocalDate date, String grade, long chapterId) throws Exception {
        JsonNode day = t.data(t.doGet("/api/admin/schedules/" + date + "?grade=" + grade, adminToken));
        for (JsonNode i : day.path("items")) {
            if (i.path("chapterId").asLong() == chapterId) return i.path("scheduleItemId").asLong();
        }
        throw new IllegalStateException("항목 없음");
    }
}
