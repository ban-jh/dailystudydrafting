package com.dailystudy.api.common.response;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class PageQueryTest {

    @Test
    void 기본값과_최대값을_적용한다() {
        assertThat(PageQuery.of(null, null)).isEqualTo(new PageQuery(1, 20));
        assertThat(PageQuery.of(0, 500).size()).isEqualTo(100);
        assertThat(PageQuery.of(3, 20).offset()).isEqualTo(40);
    }

    @Test
    void 전체_페이지_수를_계산한다() {
        PageResponse<String> page = PageResponse.of(List.of("a"), 150, PageQuery.of(1, 20));
        assertThat(page.totalPages()).isEqualTo(8);
    }
}
