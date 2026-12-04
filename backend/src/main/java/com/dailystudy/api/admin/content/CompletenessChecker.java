package com.dailystudy.api.admin.content;

import com.dailystudy.api.admin.content.ContentMapper.ChoiceRow;
import com.dailystudy.api.admin.content.ContentMapper.MaterialRow;
import com.dailystudy.api.admin.content.ContentMapper.QuestionRow;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 콘텐츠 묶음 필수 구성 검사(10_기획 5·6장). 기준 수량은 서비스 설정(MIN_*)에서 받는다.
 * 검사: 자료·문항 수, 모든 자료·문항의 출처, 문항 해설, 객관식 정답 1개·선택지 2~5개·선택지 중복, 단답 정답.
 */
public final class CompletenessChecker {

    public record Minimums(int materials, int check, int basic, int advanced) {
    }

    public record Result(boolean complete, List<String> missingItems) {
    }

    private CompletenessChecker() {
    }

    public static Result check(List<MaterialRow> materials, List<QuestionRow> questions,
            Map<Long, List<ChoiceRow>> choicesByQuestion, Minimums min) {
        List<String> missing = new ArrayList<>();
        count(missing, "학습자료", "건", materials.size(), min.materials());
        count(missing, "기초 확인 문제", "문항", countSet(questions, "CHECK"), min.check());
        count(missing, "기본 문제", "문항", countSet(questions, "BASIC"), min.basic());
        count(missing, "심화 문제", "문항", countSet(questions, "ADVANCED"), min.advanced());

        for (MaterialRow m : materials) {
            if (blank(m.source())) missing.add("학습자료 '" + m.title() + "' 출처 없음");
            if (blank(m.bodyMd())) missing.add("학습자료 '" + m.title() + "' 본문 없음");
        }
        int no = 0;
        for (QuestionRow q : questions) {
            no++;
            String name = label(q.questionSet()) + " 문항(ID " + q.questionId() + ")";
            if (blank(q.bodyMd())) missing.add(name + " 문제 없음");
            if (blank(q.explanationMd())) missing.add(name + " 해설 없음");
            if (blank(q.source())) missing.add(name + " 출처 없음");
            if ("MULTIPLE_CHOICE".equals(q.questionType())) {
                List<ChoiceRow> choices = choicesByQuestion.getOrDefault(q.questionId(), List.of());
                long correct = choices.stream().filter(ChoiceRow::isCorrect).count();
                if (choices.size() < 2 || choices.size() > 5) missing.add(name + " 선택지는 2~5개여야 함");
                if (correct != 1) missing.add(name + " 정답 선택지는 1개여야 함");
                Set<String> bodies = new HashSet<>();
                for (ChoiceRow c : choices) {
                    if (!bodies.add(c.bodyMd().trim())) {
                        missing.add(name + " 선택지 중복");
                        break;
                    }
                }
            } else if (blank(q.answerText())) {
                missing.add(name + " 정답 없음");
            }
        }
        return new Result(missing.isEmpty(), missing);
    }

    private static void count(List<String> missing, String name, String unit, int actual, int required) {
        if (actual < required) {
            missing.add(name + " " + required + unit + " 이상 필요(현재 " + actual + unit + ")");
        }
    }

    private static int countSet(List<QuestionRow> questions, String set) {
        return (int) questions.stream().filter(q -> set.equals(q.questionSet())).count();
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    static String label(String set) {
        return switch (set) {
            case "CHECK" -> "기초 확인";
            case "BASIC" -> "기본";
            case "ADVANCED" -> "심화";
            default -> set;
        };
    }
}
