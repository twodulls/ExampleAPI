package org.example.api.docs;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * springdoc 문서 전용 스키마. 런타임에는 사용되지 않으며,
 * 4xx/5xx 에러 응답(JSend)의 구조를 OpenAPI에 노출하기 위해 존재한다.
 * `data`는 optional이며(SKILL.md §6), 검증 실패 시 필드별 오류 같은 부가 정보를 담을 수 있다.
 */
@Schema(description = "에러 응답 (JSend, data optional)")
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorApiResponse(
        @Schema(description = "에러 부가 정보(선택). 예: 검증 실패 시 필드별 오류 목록. 없으면 생략된다.")
        Object data,

        @Schema(description = "HTTP 상태 코드", example = "400")
        Integer code,

        @Schema(description = "에러 메시지 — 해당 HTTP 상태 코드의 표준 description 문구",
                example = "Bad Request")
        String message
) {}
