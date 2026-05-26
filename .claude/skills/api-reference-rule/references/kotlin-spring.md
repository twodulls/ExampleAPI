# Kotlin + Spring Boot — API Reference 작성 매핑

SKILL.md §1~§7 규칙을 Kotlin + Spring Boot에서 어떻게 코드로 표현하는지 매핑한다. **SKILL.md를 먼저 읽었다고 가정한다.** 어노테이션 종류는 java-spring.md와 동일하나 Kotlin 관용구(data class, nullable `?`, `@field:` use-site target)에서 차이가 있다.

## 0. 사전 준비

**의존성 (Gradle Kotlin DSL)**
```kotlin
dependencies {
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:2.x.x")
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin")
}
```

**OpenAPI 3.1 출력 활성화** — `application.yml`
```yaml
springdoc:
  api-docs:
    version: openapi_3_1
    path: /v3/api-docs
  swagger-ui:
    path: /swagger-ui.html
```

## 1. info 블록 표현 방법

```kotlin
@Bean
fun apiInfo(): OpenAPI = OpenAPI().info(
    Info()
        .title("User Service API")
        .version("1.2.0")
        .description("""
            ### 서비스 소개
            사용자 계정 및 프로필을 관리하는 API.

            ### 인증 방식
            - 모든 API는 JWT 인증 필요 (`bearerAuth`)
            - `Authorization: Bearer {token}` 헤더 필수
        """.trimIndent())
)
```

## 2. server / 라우팅 표현 방법

```kotlin
@RestController
@RequestMapping("/commerce/user-service-admin/api/v1/users")
class UserController {
    @GetMapping("/{id}/orders/{orderId}")
    fun getOrder(
        @PathVariable id: String,
        @PathVariable orderId: String,
    ): ResponseEntity<ApiResponseBody<OrderResponse>> { /* ... */ }
}
```

`@RequestMapping`은 `/{domain}/{service-role}/api/v{N}/{resource}`. path variable 명은 SKILL.md §2 규칙 그대로.

## 3. Operation 메타데이터 표현 방법

매핑 표는 java-spring.md §3과 동일. Kotlin에서 특히 주의할 점:
- 어노테이션 대상은 java-spring과 동일 (`@Operation`, `@ApiResponses`, `@ApiResponse`, `@Parameter`).
- 메서드/파라미터에 부착 시 use-site target은 따로 지정할 필요 없음(default가 메서드/파라미터).

### 좋은 예 / 나쁜 예

```kotlin
// O 좋은 예
@Operation(
    operationId = "getUserById",
    summary = "사용자 정보 조회",
    description = "id로 단일 사용자를 조회한다. 탈퇴한 사용자는 404를 반환한다.",
)
@ApiResponses(
    ApiResponse(
        responseCode = "200", description = "OK",
        content = [Content(schema = Schema(implementation = UserResponse::class))],
    ),
    ApiResponse(responseCode = "404", description = "Not Found",
        ref = "#/components/responses/NotFound"),
)
@GetMapping("/{id}")
fun getUserById(
    @Parameter(description = "조회할 사용자의 ID", required = true)
    @PathVariable id: String,
): ResponseEntity<ApiResponseBody<UserResponse>> { /* ... */ }
```

```kotlin
// X 나쁜 예
@Operation(summary = "user")                 // 동사 없음
@GetMapping("/{id}")                          // operationId 미지정
fun get(@PathVariable id: String) = Unit       // @Parameter/description 없음, @ApiResponse 없음
```

## 4. securitySchemes 표현 방법

java-spring.md §4와 거의 동일. Kotlin DSL:

```kotlin
@Bean
fun apiInfo(): OpenAPI = OpenAPI()
    .info(Info().title("User Service API").version("1.2.0") /* ... */)
    .components(
        Components().addSecuritySchemes(
            "bearerAuth",
            SecurityScheme()
                .type(SecurityScheme.Type.HTTP)
                .scheme("bearer")
                .bearerFormat("JWT")
                .description(
                    "JWT 기반 인증. `Authorization: Bearer {token}` 헤더로 전달. " +
                        "토큰은 `/auth/login`에서 발급."
                ),
        )
    )
    .addSecurityItem(SecurityRequirement().addList("bearerAuth"))

// 인증 불필요 엔드포인트
@SecurityRequirements
@GetMapping("/health")
fun health(): ResponseEntity<String> = ResponseEntity.ok("OK")
```

## 5. DTO/스키마 표현 방법

- **data class** 사용. 요청/응답 분리.
- **`@field:Schema(...)`** 로 use-site target을 `field`로 명시한다 — Kotlin은 프로퍼티가 getter/field/parameter 셋으로 컴파일되므로 어노테이션 부착 위치를 명시하지 않으면 springdoc이 못 읽을 수 있다.
- nullable은 Kotlin 타입(`String?`)으로 표현. `@Schema(nullable=true)` 금지 — OpenAPI 3.1 출력에서 자동으로 `type: ["string","null"]`로 나간다.

```kotlin
// O 요청/응답 분리, @field: target 명시, nullable은 Kotlin ?
@Schema(description = "사용자 생성 요청")
data class CreateUserRequest(
    @field:Schema(
        description = "사용자 이메일",
        example = "user@example.com",
        format = "email",
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val email: String,

    @field:Schema(
        description = "표시 이름",
        example = "홍길동",
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val name: String,
)

@Schema(description = "사용자 응답")
data class UserResponse(
    @field:Schema(
        description = "사용자 ID",
        example = "550e8400-e29b-41d4-a716-446655440000",
        format = "uuid",
    )
    val id: String,

    @field:Schema(description = "사용자 이메일", example = "user@example.com", format = "email")
    val email: String,

    @field:Schema(description = "탈퇴 일시 (탈퇴 안 한 경우 null)", format = "date-time")
    val deletedAt: Instant?,  // nullable은 Kotlin ?로 표현
)
```

```kotlin
// X 자동 생성 해시, @field 미사용, @Schema(nullable=true) 사용
class UserDto1a2b3c {
    @Schema(nullable = true)              // 금지 — Kotlin ?로 표현해야 함
    var email: String? = null              // description/example 없음
}
```

## 6. JSend 응답 바디 구현 방법

```kotlin
data class ApiResponseBody<T>(
    val data: T?,
    val code: Int,
    val message: String?,
) {
    companion object {
        fun <T> ok(data: T): ApiResponseBody<T> = ApiResponseBody(data, 200, "OK")
        fun error(code: Int, message: String): ApiResponseBody<Unit> =
            ApiResponseBody(null, code, message)
        // 4xx/5xx에서 data는 optional — 검증 오류 상세 등 추가 정보가 필요할 때 사용
        fun <T> error(code: Int, message: String, data: T): ApiResponseBody<T> =
            ApiResponseBody(data, code, message)
    }
}
```

**컨트롤러 사용**:
```kotlin
@GetMapping("/{id}")
fun getUserById(@PathVariable id: String): ResponseEntity<ApiResponseBody<UserResponse>> =
    ResponseEntity.ok(ApiResponseBody.ok(userService.findById(id)))
```

**204 No Content (Delete)**:
```kotlin
@DeleteMapping("/{id}")
fun deleteUser(@PathVariable id: String): ResponseEntity<Unit> {
    userService.delete(id)
    return ResponseEntity.noContent().build()
}
```

**공통 에러 응답** — `@RestControllerAdvice`:
```kotlin
@RestControllerAdvice
class GlobalExceptionHandler {
    @ExceptionHandler(EntityNotFoundException::class)
    fun notFound(e: EntityNotFoundException): ResponseEntity<ApiResponseBody<Unit>> =
        ResponseEntity.status(404).body(ApiResponseBody.error(404, e.message ?: "Not Found"))
    // 400, 401, 403, 409, 500 ...
}
```

## 7. Kotlin + Spring Boot 고유 PR 체크리스트

SKILL.md §7 공통 체크리스트에 **추가**로 다음을 확인한다.

- [ ] DTO 프로퍼티에 `@field:Schema(...)`로 use-site target이 명시되어 있는가?
- [ ] nullable이 Kotlin `?`로 표현되어 있고 `@Schema(nullable = true)`는 사용되지 않았는가?
- [ ] `data class`로 정의되었고 요청/응답이 분리되어 있는가?
- [ ] `@RestControllerAdvice`가 등록되어 있고 공통 에러 응답이 JSend 포맷을 따르는가?
- [ ] `ResponseEntity<>` 반환이 `@ResponseStatus`와 혼용되지 않고 일관되는가?
- [ ] Kotlin Nullable과 Bean Validation(`@NotNull`, `@Size` 등) 사용이 일관되는가? (`val email: String` + `@field:NotBlank` vs `val email: String?`)
