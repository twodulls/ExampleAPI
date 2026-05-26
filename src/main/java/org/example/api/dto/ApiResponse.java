package org.example.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "JSend 포맷 공통 응답 바디")
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(
        @Schema(description = "응답 데이터 페이로드. 2xx 응답에서 필수, 그 외에는 생략될 수 있다.")
        T data,

        @Schema(description = "HTTP 상태 코드", example = "200")
        Integer code,

        @Schema(description = "응답 메시지", example = "OK")
        String message
) {
    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(data, 200, "OK");
    }

    public static <T> ApiResponse<T> created(T data) {
        return new ApiResponse<>(data, 201, "Created");
    }

    public static ApiResponse<Void> error(int code, String message) {
        return new ApiResponse<>(null, code, message);
    }

    // 4xx/5xx에서 data는 optional (SKILL.md §6) — 검증 오류 상세 등 부가 정보가 필요할 때 사용.
    public static <T> ApiResponse<T> error(int code, String message, T data) {
        return new ApiResponse<>(data, code, message);
    }
}