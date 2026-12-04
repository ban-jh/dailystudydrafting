package com.dailystudy.api.user.student;

import static org.assertj.core.api.Assertions.assertThat;

import com.dailystudy.api.admin.content.ContentMapper.ChoiceRow;
import com.dailystudy.api.admin.content.ContentMapper.QuestionRow;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** 채점·점수 규칙과 개인 학습일 조정 가능 조건 단위 테스트 (10_기획 8장, 11_화면컨텐츠 7.2·7.3) */
class StudyRulesTest {

    @ParameterizedTest
    @CsvSource({"5,5,100", "3,5,60", "1,3,33", "2,3,67", "0,5,0", "0,0,0", "7,9,78"})
    void 점수는_맞힌_수_나누기_전체_곱하기_100_반올림(int correct, int total, int expected) {
        assertThat(StudyService.score(correct, total)).isEqualTo(expected);
    }

    private static final QuestionRow MC = new QuestionRow(1L, 1L, "BASIC", "MULTIPLE_CHOICE", "q", null, "e", null, "s", 1);
    private static final QuestionRow SA = new QuestionRow(2L, 1L, "BASIC", "SHORT_ANSWER", "q", "x = 3", "e", null, "s", 1);
    private static final List<ChoiceRow> CHOICES = List.of(
            new ChoiceRow(10L, 1L, "①", "a", false, 1), new ChoiceRow(11L, 1L, "②", "b", true, 2));

    @Test
    void 객관식은_정답_선택지일_때만_맞다() {
        assertThat(StudyService.grade(MC, CHOICES, new StudyService.AnswerInput(1L, 11L, null))).isTrue();
        assertThat(StudyService.grade(MC, CHOICES, new StudyService.AnswerInput(1L, 10L, null))).isFalse();
        assertThat(StudyService.grade(MC, CHOICES, new StudyService.AnswerInput(1L, 999L, null))).isFalse();
    }

    @Test
    void 단답형은_공백과_대소문자를_무시한다_미응답은_오답() {
        assertThat(StudyService.grade(SA, List.of(), new StudyService.AnswerInput(2L, null, "  X  =   3 "))).isTrue();
        assertThat(StudyService.grade(SA, List.of(), new StudyService.AnswerInput(2L, null, "x=3"))).isFalse();
        assertThat(StudyService.grade(SA, List.of(), new StudyService.AnswerInput(2L, null, " "))).isFalse();
        assertThat(StudyService.grade(SA, List.of(), null)).isFalse();
    }

    @Test
    void 옮길_수_있는_항목은_오늘_이후_또는_지난_7일_안의_미완료() {
        LocalDate today = LocalDate.of(2026, 12, 4);
        assertThat(StudentCalendarService.movable(today, true, today)).isTrue();
        assertThat(StudentCalendarService.movable(today.plusDays(3), true, today)).isTrue();
        assertThat(StudentCalendarService.movable(today.minusDays(7), false, today)).isTrue();
        assertThat(StudentCalendarService.movable(today.minusDays(7), true, today)).isFalse();
        assertThat(StudentCalendarService.movable(today.minusDays(8), false, today)).isFalse();
    }

    @Test
    void 연결_코드는_8자리_혼동_문자_제외() {
        for (int i = 0; i < 50; i++) {
            assertThat(StudentAccountService.newCode()).hasSize(8).doesNotContainPattern("[01OIL]");
        }
        assertThat(StudentAccountService.maskEmail("parent@test.local")).isEqualTo("pa***@test.local");
    }
}
