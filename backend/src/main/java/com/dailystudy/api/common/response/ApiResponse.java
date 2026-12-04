package com.dailystudy.api.common.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/**
 * 공통 응답 래퍼 (12_개발기준 3장).
 * 성공: { success, data, message } / 실패: { success, data:null, error, message, fieldErrors }
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(
        boolean success,
        T data,
        String message,
        String error,
        List<FieldError> fieldErrors) {

    public record FieldError(String field, String message) {
    }

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(true, data, null, null, null);
    }

    public static <T> ApiResponse<T> ok(T data, String message) {
        return new ApiResponse<>(true, data, message, null, null);
    }

    public static ApiResponse<Void> fail(String error, String message) {
        return new ApiResponse<>(false, null, message, error, null);
    }

    public static ApiResponse<Void> fail(String error, String message, List<FieldError> fieldErrors) {
        return new ApiResponse<>(false, null, message, error, fieldErrors);
    }
}
