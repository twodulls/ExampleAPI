package org.example.api.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    private static final String BEARER_AUTH = "bearerAuth";

    @Bean
    public OpenAPI exampleApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Tutorial Service API")
                        .version("1.0.0")
                        .description("""
                                ### 서비스 소개
                                튜토리얼 컨텐츠 등록/조회/수정/삭제를 제공하는 예제 API.

                                ### 인증 방식
                                > 예제 - 인증 방식이 있을 경우 아래처럼 작성 필요

                                - 모든 API는 JWT 인증을 사용한다 (`bearerAuth`).
                                - `Authorization: Bearer {token}` 헤더 필수.
                                - 토큰 만료 시 401 응답, 갱신은 `/auth/refresh` 호출.
                                """))
                .servers(List.of(
                        new Server().url("http://localhost:8080").description("Local")
                ))
                .components(new Components()
                        .addSecuritySchemes(BEARER_AUTH, new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("JWT 기반 인증. `Authorization: Bearer {token}` 헤더로 전달. "
                                        + "토큰은 `/auth/login`에서 발급, 만료 시 `/auth/refresh`로 갱신한다.")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH));
    }
}