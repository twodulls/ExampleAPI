package org.example.api.docs;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import org.example.api.dto.TutorialResponse;

import java.util.List;

/**
 * springdoc 문서 전용 스키마. 런타임에는 사용되지 않으며,
 * `ApiResponse<List<TutorialResponse>>`의 구체 구조를 OpenAPI에 노출하기 위해 존재한다.
 */
@Schema(description = "튜토리얼 목록 응답 (JSend)")
public record TutorialListApiResponse(
        @ArraySchema(schema = @Schema(implementation = TutorialResponse.class,
                description = "튜토리얼 항목"))
        List<TutorialResponse> data,

        @Schema(description = "HTTP 상태 코드", example = "200")
        Integer code,

        @Schema(description = "응답 메시지", example = "OK")
        String message
) {}
