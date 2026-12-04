package com.dailystudy.api.admin.content;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.dailystudy.api.admin.content.ContentMapper.ChoiceRow;
import com.dailystudy.api.admin.content.ContentMapper.MaterialRow;
import com.dailystudy.api.admin.content.ContentMapper.QuestionRow;
import com.dailystudy.api.common.error.BusinessException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** 필수 구성 검사와 검수 상태 전이 규칙 단위 테스트 (20_개발진행순서 3·4단계 완료 기준). */
class ContentRulesTest {

    private static final CompletenessChecker.Minimums MIN = new CompletenessChecker.Minimums(1, 1, 5, 3);

    private static QuestionRow mc(long id, String set) {
        return new QuestionRow(id, 1L, set, "MULTIPLE_CHOICE", "문제", null, "해설", null, "출처", 1);
    }

    private static List<ChoiceRow> choices(long qid, int correct) {
        List<ChoiceRow> list = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            list.add(new ChoiceRow((long) (qid * 10 + i), qid, "①", "보기" + i, i == correct, i));
        }
        return list;
    }

    @Test
    void 기준을_모두_채우면_COMPLETE() {
        List<QuestionRow> qs = new ArrayList<>();
        Map<Long, List<ChoiceRow>> cs = new HashMap<>();
        long id = 1;
        for (String set : List.of("CHECK", "BASIC", "BASIC", "BASIC", "BASIC", "BASIC", "ADVANCED", "ADVANCED", "ADVANCED")) {
            qs.add(mc(id, set));
            cs.put(id, choices(id, 0));
            id++;
        }
        var result = CompletenessChecker.check(List.of(new MaterialRow(1L, 1L, "자료", "본문", "출처", 1)), qs, cs, MIN);
        assertThat(result.complete()).isTrue();
        assertThat(result.missingItems()).isEmpty();
    }

    @Test
    void 정답_없음_선택지_중복_출처_없음을_찾는다() {
        QuestionRow noSource = new QuestionRow(1L, 1L, "CHECK", "MULTIPLE_CHOICE", "문제", null, "해설", null, " ", 1);
        List<ChoiceRow> dup = List.of(new ChoiceRow(1L, 1L, "①", "같음", false, 1), new ChoiceRow(2L, 1L, "②", "같음", false, 2));
        QuestionRow shortNoAnswer = new QuestionRow(2L, 1L, "BASIC", "SHORT_ANSWER", "문제", " ", "해설", null, "출처", 1);
        var result = CompletenessChecker.check(List.of(), List.of(noSource, shortNoAnswer), Map.of(1L, dup), MIN);
        assertThat(result.complete()).isFalse();
        assertThat(String.join("|", result.missingItems()))
                .contains("학습자료 1건 이상 필요(현재 0건)")
                .contains("출처 없음")
                .contains("정답 선택지는 1개여야 함")
                .contains("선택지 중복")
                .contains("기본 문항(ID 2) 정답 없음");
    }

    @ParameterizedTest
    @CsvSource({"SUBMIT,DRAFT", "SUBMIT,REJECTED", "APPROVE,REVIEW_PENDING", "REJECT,REVIEW_PENDING",
            "SUSPEND,APPROVED", "RESUME,SUSPENDED"})
    void 허용된_상태_전이(ReviewService.Action action, String from) {
        ReviewService.checkTransition(action, from);
    }

    @ParameterizedTest
    @CsvSource({"SUBMIT,APPROVED", "SUBMIT,REVIEW_PENDING", "APPROVE,DRAFT", "APPROVE,APPROVED", "REJECT,APPROVED",
            "SUSPEND,DRAFT", "SUSPEND,SUSPENDED", "RESUME,APPROVED", "RESUME,REJECTED"})
    void 규칙을_벗어난_전이는_INVALID_STATE(ReviewService.Action action, String from) {
        assertThatThrownBy(() -> ReviewService.checkTransition(action, from))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode().name()).isEqualTo("INVALID_STATE");
    }
}
