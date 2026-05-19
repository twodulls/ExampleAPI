package org.example.api.docs;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * springdoc 문서 전용 스키마. 런타임에는 사용되지 않으며,
 * 4xx/5xx 에러 응답(`data` 없이 `code`/`message`)의 구조를 OpenAPI에 노출하기 위해 존재한다.
 */
@Schema(description = "에러 응답 (JSend, data 없음)")
public record ErrorApiResponse(
        @Schema(description = "HTTP 상태 코드", example = "400")
        Integer code,

        @Schema(description = "에러 메시지 — 해당 HTTP 상태 코드의 표준 description 문구",
                example = "Bad Request")
        String message
) {}
