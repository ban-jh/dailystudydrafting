package com.dailystudy.api.common.response;

import java.util.List;

/** 목록 응답: { items, totalCount, page, pageSize, totalPages } */
public record PageResponse<T>(List<T> items, long totalCount, int page, int pageSize, int totalPages) {

    public static <T> PageResponse<T> of(List<T> items, long totalCount, PageQuery query) {
        int totalPages = (int) Math.ceil((double) totalCount / query.size());
        return new PageResponse<>(items, totalCount, query.page(), query.size(), totalPages);
    }
}
