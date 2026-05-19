package org.example.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import org.example.api.model.Tutorial;

@Schema(description = "튜토리얼 응답")
public record TutorialResponse(
        @Schema(description = "튜토리얼 ID", example = "1")
        Integer id,

        @Schema(description = "튜토리얼 제목", example = "Spring Boot 입문")
        String title,

        @Schema(description = "튜토리얼 설명", example = "Spring Boot 기초 개념과 예제 코드를 다룬다.")
        String description,

        @Schema(description = "공개 여부", example = "false")
        Boolean published
) {
    public static TutorialResponse from(Tutorial tutorial) {
        return new TutorialResponse(
                tutorial.getId(),
                tutorial.getTitle(),
                tutorial.getDescription(),
                tutorial.isPublished()
        );
    }
}
