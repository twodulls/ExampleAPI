# Java + Spring Boot — API Reference 작성 매핑

SKILL.md §1~§7 규칙을 Java + Spring Boot에서 어떻게 코드로 표현하는지 매핑한다. **이 문서를 읽기 전에 SKILL.md를 먼저 읽었다고 가정한다** — 규칙의 *의도*는 SKILL.md에 있고, 이 문서는 *코드 표현*만 다룬다.

## 0. 사전 준비

**의존성 (Maven 예시)**
```xml
<dependency>
    <groupId>org.springdoc</groupId>
    <artifactId>springdoc-openapi-starter-webmvc-ui</artifactId>
    <version>2.x.x</version>
</dependency>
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

**자동 문서 엔드포인트**
- OpenAPI JSON: `/v3/api-docs`
- Swagger UI: `/swagger-ui.html`

## 1. info 블록 표현 방법

`OpenAPI` Bean으로 작성. `description`은 Markdown 텍스트 블록 사용 (`### 서비스 소개`, `### 인증 방식` 섹션 포함).

```java
@Bean
public OpenAPI apiInfo() {
    return new OpenAPI().info(new Info()
            .title("User Service API")
            .version("1.2.0")
            .description("""
                    ### 서비스 소개
                    사용자 계정 및 프로필을 관리하는 API.

                    ### 인증 방식
                    - 모든 API는 JWT 인증 필요 (`bearerAuth`)
                    - `Authorization: Bearer {token}` 헤더 필수
                    - 토큰 만료 시 401 응답, 갱신은 `/auth/refresh` 호출
                    """));
}
```

## 2. server / 라우팅 표현 방법

```java
@RestController
@RequestMapping("/commerce/user-service-admin/api/v1/users")
public class UserController {
    // 단일 리소스(user)는 {id}, 부속 리소스(order)는 {orderId}
    @GetMapping("/{id}/orders/{orderId}")
    public ResponseEntity<?> getOrder(@PathVariable String id,
                                      @PathVariable String orderId) { ... }
}
```

- `@RequestMapping`은 `/{domain}/{service-role}/api/v{N}/{resource}` 구조.
- path variable 명은 SKILL.md §2 규칙대로 (단일 식별자는 `{id}`, 부속은 camelCase).

서버 환경별 설정은 `OpenAPI` Bean의 `.servers(...)`로 추가.

## 3. Operation 메타데이터 표현 방법

| SKILL.md 규칙 | 어노테이션 |
|---|---|
| tags | `@Tag`(클래스 레벨) — 사전 정의 태그만 사용. `name`+`description` 동반. |
| summary | `@Operation(summary=...)` — 40자, 동사 시작 |
| operationId | `@Operation(operationId=...)` — camelCase, 전역 유일 |
| description | `@Operation(description=...)` — 빈 문자열 금지 |
| parameters | `@Parameter(name, in, schema, required, description)` — description 필수 |
| requestBody Content-Type | `@RequestBody` + `consumes = MediaType.APPLICATION_JSON_VALUE` (charset 제거) |
| responses | `@ApiResponses({ @ApiResponse(...) })` — 성공 1개 + 4xx/5xx |

### 좋은 예 / 나쁜 예

```java
// O 좋은 예
@Operation(
    operationId = "getUserById",
    summary = "사용자 정보 조회",
    description = "id로 단일 사용자를 조회한다. 탈퇴한 사용자는 404를 반환한다.")
@ApiResponses({
    @ApiResponse(responseCode = "200", description = "OK",
        content = @Content(schema = @Schema(implementation = UserResponse.class))),
    @ApiResponse(responseCode = "404", description = "Not Found",
        ref = "#/components/responses/NotFound")
})
@GetMapping("/{id}")
public ResponseEntity<UserResponse> getUserById(
    @Parameter(description = "조회할 사용자의 ID", required = true)
    @PathVariable String id) { ... }
```

```java
// X 나쁜 예
@Operation(summary = "user")              // 동사 없음, 의미 없음
@GetMapping("/{id}")                       // operationId 미지정 → 자동 생성값 방치
public ResponseEntity<?> get(
    @PathVariable String id) { }           // @Parameter/description 없음, @ApiResponse 없음
```

## 4. securitySchemes 표현 방법

`OpenAPI` Bean에 `Components.addSecuritySchemes(...)`로 등록 + 전역 또는 operation 단위 `SecurityRequirement`.

```java
@Bean
public OpenAPI apiInfo() {
    return new OpenAPI()
        .info(new Info().title("User Service API").version("1.2.0") /* ... */)
        .components(new Components().addSecuritySchemes("bearerAuth",
            new SecurityScheme()
                .type(SecurityScheme.Type.HTTP)
                .scheme("bearer")
                .bearerFormat("JWT")
                .description("JWT 기반 인증. `Authorization: Bearer {token}` 헤더로 전달. "
                           + "토큰은 `/auth/login`에서 발급.")))
        .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
}

// 인증 불필요한 엔드포인트만 비활성화
@SecurityRequirements({})
@GetMapping("/health")
public ResponseEntity<String> health() { ... }
```

## 5. DTO/스키마 표현 방법

- record 또는 class 사용. **요청·응답 클래스를 분리한다.**
- `@Schema(description=..., example=..., format=..., requiredMode=REQUIRED)` 부착.
- nullable은 Java 타입(예: `String` vs Optional처리)으로 표현하고, OpenAPI 3.1 출력에서 `type: ["string","null"]`로 나오게 둔다. `@Schema(nullable=true)` 쓰지 말 것.

```java
// O 요청/응답 분리, 의미 있는 이름, property 메타데이터 완비
@Schema(description = "사용자 생성 요청")
public record CreateUserRequest(
        @Schema(description = "사용자 이메일", example = "user@example.com",
                format = "email", requiredMode = Schema.RequiredMode.REQUIRED)
        String email,

        @Schema(description = "표시 이름", example = "홍길동",
                requiredMode = Schema.RequiredMode.REQUIRED)
        String name
) {}

@Schema(description = "사용자 응답")
public record UserResponse(
        @Schema(description = "사용자 ID",
                example = "550e8400-e29b-41d4-a716-446655440000", format = "uuid")
        String id,
        @Schema(description = "사용자 이메일", example = "user@example.com", format = "email")
        String email
) {}
```

```java
// X 자동 생성 해시 이름, 요청/응답 겸용, 메타데이터 없음
public class UserDto1a2b3c {              // 해시성 이름
    public String email;                  // description/example 없음
    // CreateUser와 Response를 한 클래스로 겸용
}
```

## 6. JSend 응답 바디 구현 방법

**공통 응답 wrapper** (record 권장):

```java
public record ApiResponseBody<T>(T data, int code, String message) {
    public static <T> ApiResponseBody<T> ok(T data) {
        return new ApiResponseBody<>(data, 200, "OK");
    }
    public static ApiResponseBody<Void> error(int code, String message) {
        return new ApiResponseBody<>(null, code, message);
    }
    // 4xx/5xx에서 data는 optional — 검증 오류 상세 등 추가 정보가 필요할 때 사용
    public static <T> ApiResponseBody<T> error(int code, String message, T data) {
        return new ApiResponseBody<>(data, code, message);
    }
}
```

**컨트롤러 사용**:
```java
@GetMapping("/{id}")
public ResponseEntity<ApiResponseBody<UserResponse>> getUserById(@PathVariable String id) {
    UserResponse user = userService.findById(id);
    return ResponseEntity.ok(ApiResponseBody.ok(user));
}
```

**204 No Content (Delete)**:
```java
@DeleteMapping("/{id}")
public ResponseEntity<Void> deleteUser(@PathVariable String id) {
    userService.delete(id);
    return ResponseEntity.noContent().build();
}
```

**공통 에러 응답** — `@RestControllerAdvice`로 일원화:
```java
@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(EntityNotFoundException.class)
    public ResponseEntity<ApiResponseBody<Void>> notFound(EntityNotFoundException e) {
        return ResponseEntity.status(404).body(ApiResponseBody.error(404, e.getMessage()));
    }
    // 400, 401, 403, 409, 500 ...
}
```

**공통 `@ApiResponse` 합성 어노테이션**으로 4xx/5xx 응답을 재사용:
```java
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@ApiResponse(responseCode = "400", description = "Bad Request",
    content = @Content(schema = @Schema(implementation = ApiResponseBody.class)))
@ApiResponse(responseCode = "401", description = "Unauthorized",
    content = @Content(schema = @Schema(implementation = ApiResponseBody.class)))
@ApiResponse(responseCode = "500", description = "Internal Server Error",
    content = @Content(schema = @Schema(implementation = ApiResponseBody.class)))
public @interface CommonErrorResponses {}
```

## 7. Java + Spring Boot 고유 PR 체크리스트

SKILL.md §7 공통 체크리스트에 **추가**로 다음을 확인한다.

- [ ] `@RestControllerAdvice`가 등록되어 있고 공통 에러 응답이 JSend 포맷을 따르는가?
- [ ] `@RequestMapping` consumes/produces가 `application/json`이고 charset이 제거되어 있는가?
- [ ] `ResponseEntity<>`와 `@ResponseStatus` 사용이 일관되는가? (혼용 금지)
- [ ] 공통 에러 응답에 합성 어노테이션(`@CommonErrorResponses` 등)이 적용되어 있는가?
- [ ] record/class에 Bean Validation(`@NotNull`, `@Size`)과 `@Schema(requiredMode=REQUIRED)`가 일관되는가?
- [ ] `@Schema(nullable=true)`가 사용되지 않았는가? (OpenAPI 3.1 타입 배열로 자동 변환)