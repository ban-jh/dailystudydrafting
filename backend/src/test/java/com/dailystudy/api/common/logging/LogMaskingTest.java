package com.dailystudy.api.common.logging;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LogMaskingTest {

    @Test
    void 이메일은_앞_두_글자만_남긴다() {
        assertThat(LogMasking.mask("login ok: student01@example.com"))
                .isEqualTo("login ok: st***@example.com");
    }

    @Test
    void 휴대전화_가운데를_가린다() {
        assertThat(LogMasking.mask("phone=010-1234-5678")).isEqualTo("phone=010-****-5678");
        assertThat(LogMasking.mask("phone 01012345678")).isEqualTo("phone 010-****-5678");
    }

    @Test
    void 비밀번호와_토큰_키의_값을_가린다() {
        assertThat(LogMasking.mask("{\"name\":\"kim\",\"password\":\"pa ss!\"}"))
                .isEqualTo("{\"name\":\"kim\",\"password\":\"****\"}");
        assertThat(LogMasking.mask("password=secret123&next=1")).isEqualTo("password=****&next=1");
        assertThat(LogMasking.mask("refreshToken: abc.def")).isEqualTo("refreshToken: ****");
    }

    @Test
    void 비슷한_이름의_다른_키는_가리지_않는다() {
        assertThat(LogMasking.mask("errorCode=NOT_FOUND")).isEqualTo("errorCode=NOT_FOUND");
    }

    @Test
    void Bearer_토큰과_JWT를_가린다() {
        assertThat(LogMasking.mask("Bearer abc123")).isEqualTo("Bearer ****");
        assertThat(LogMasking.mask("jwt eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIn0.sig_part-1"))
                .isEqualTo("jwt [JWT]");
    }

    @Test
    void 관계없는_숫자와_문장은_그대로_둔다() {
        assertThat(LogMasking.mask("chapterId=1023 score=80 attempt 20261204"))
                .isEqualTo("chapterId=1023 score=80 attempt 20261204");
        assertThat(LogMasking.mask(null)).isNull();
    }
}
