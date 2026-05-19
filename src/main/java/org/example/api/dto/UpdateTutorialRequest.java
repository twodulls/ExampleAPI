package org.example.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "튜토리얼 수정 요청")
public record UpdateTutorialRequest(
        @Schema(description = "튜토리얼 제목", example = "Spring Boot 심화",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank
        String title,

        @Schema(description = "튜토리얼 설명", example = "Spring Boot AOP, 트랜잭션, 보안을 다룬다.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank
        String description,

        @Schema(description = "공개 여부", example = "true",
                requiredMode = Schema.RequiredMode.REQUIRED)
        Boolean published
) {}
