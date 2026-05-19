package org.example.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "튜토리얼 생성 요청")
public record CreateTutorialRequest(
        @Schema(description = "튜토리얼 제목", example = "Spring Boot 입문",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank
        String title,

        @Schema(description = "튜토리얼 설명", example = "Spring Boot 기초 개념과 예제 코드를 다룬다.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank
        String description,

        @Schema(description = "공개 여부. 생성 시점 기본값은 false.", example = "false")
        Boolean published
) {}
