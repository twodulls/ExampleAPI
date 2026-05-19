# 규칙 → Spring 어노테이션 매핑 (상세)

SKILL.md의 요약 매핑으로 부족할 때 읽는 상세 가이드. springdoc-openapi(`org.springdoc:springdoc-openapi-starter-webmvc-ui`) 기준이다.

## 목차
- [1. springdoc 기본 설정](#1-springdoc-기본-설정)
- [2. 태그 사전 정의와 사용](#2-태그-사전-정의와-사용)
- [3. 공통 에러 응답 재사용](#3-공통-에러-응답-재사용)
- [4. JSend 응답 래퍼](#4-jsend-응답-래퍼)
- [5. nullable 처리 (OpenAPI 3.1)](#5-nullable-처리-openapi-31)
- [6. enum / format 처리](#6-enum--format-처리)
- [7. examples 작성](#7-examples-작성)
- [8. 자주 나오는 안티패턴](#8-자주-나오는-안티패턴)

---

## 1. springdoc 기본 설정

`application.yml`:
```yaml
springdoc:
  api-docs:
    version: openapi_3_1        # OpenAPI 3.1 출력 (nullable 배열 표현 등)
    path: /v3/api-docs
  swagger-ui:
    path: /swagger-ui.html
  default-produces-media-type: application/json
  default-consumes-media-type: application/json
```

`default-produces/consumes-media-type`을 `application/json`으로 두면 `;charset=UTF-8`이 붙는 문제를 예방한다. 그래도 개별 메서드에서 `produces`/`consumes`를 명시할 때 charset을 넣지 않도록 주의한다.

## 2. 태그 사전 정의와 사용

태그는 "최상위에 사전 정의"가 원칙이다. `OpenAPI` Bean에서 한 번 정의하고, 컨트롤러에서는 그 이름만 참조한다.

```java
@Bean
public OpenAPI apiInfo() {
    return new OpenAPI()
            .info(...)
        .tags(List.of(
            new Tag().name("users").description("사용자 계정 관리"),
            new Tag().name("orders").description("주문 생성 및 조회")
    ));
}
```

컨트롤러는 이름만 참조 (description 중복 작성하지 않음):
```java
@Tag(name = "users")   // 사전 정의된 이름과 정확히 일치
@RestController
@RequestMapping("/commerce/user-service-admin/api/v1/users")
public class UserController { ... }
```

태그 이름은 kebab-case 또는 단수 명사 중 하나로 문서 전체에서 일관되게. `users`와 `order-item`을 섞지 말 것 — 복수형으로 갈지 단수로 갈지 한 문서 내에서 통일한다.

## 3. 공통 에러 응답 재사용

원문은 "공통 에러 응답은 `components.responses`로 빼서 `$ref`로 재사용"이라고 한다. 어노테이션에서는 두 가지 방법을 조합한다.

### (a) components.responses 등록 — OpenAPI Bean에서
```java
ApiResponse badRequest = new ApiResponse()
        .description("Bad Request")
        .content(new Content().addMediaType("application/json",
                new MediaType().schema(new Schema<>().$ref("#/components/schemas/ErrorResponse"))));

new OpenAPI().components(new Components()
    .addResponses("BadRequest", badRequest)
    .addResponses("Unauthorized", ...)
    .addResponses("NotFound", ...)
    .addResponses("InternalServerError", ...));
```

### (b) 합성 커스텀 어노테이션 — 반복 부착을 줄임
```java
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@ApiResponse(responseCode = "400", description = "Bad Request",
        ref = "#/components/responses/BadRequest")
@ApiResponse(responseCode = "401", description = "Unauthorized",
        ref = "#/components/responses/Unauthorized")
@ApiResponse(responseCode = "500", description = "Internal Server Error",
        ref = "#/components/responses/InternalServerError")
public @interface CommonErrorResponses {}
```

컨트롤러에서는:
```java
@Operation(operationId = "getUserById", summary = "사용자 정보 조회",
        description = "id로 단일 사용자를 조회한다.")
@ApiResponse(responseCode = "200", description = "OK",
        content = @Content(schema = @Schema(implementation = UserResponse.class)))
@ApiResponse(responseCode = "404", description = "Not Found",
        ref = "#/components/responses/NotFound")
@CommonErrorResponses
@GetMapping("/{id}")
public ResponseEntity<UserResponse> getUserById(...) { ... }
```

실제 에러 응답 생성은 `@RestControllerAdvice`에서 JSend 포맷으로 처리한다(아래 §4).

## 4. JSend 응답 래퍼

응답 바디는 `data` / `code` / `message` 구조다. 공통 래퍼 클래스를 만들어 일관성을 강제한다.

```java
@Schema(description = "공통 응답 래퍼")
public record ApiResult<T>(
        @Schema(description = "응답 페이로드. 2xx에서는 필수, 그 외에는 null 가능")
        T data,
        @Schema(description = "HTTP 상태 코드", example = "200",
                requiredMode = Schema.RequiredMode.REQUIRED)
        Integer code,
        @Schema(description = "응답 메시지. 값이 없으면 null", example = "OK",
                requiredMode = Schema.RequiredMode.REQUIRED)
        String message
) {
    public static <T> ApiResult<T> ok(T data) {
        return new ApiResult<>(data, 200, "OK");
    }
    public static ApiResult<Void> error(int code, String message) {
        return new ApiResult<>(null, code, message);  // data 없이 code/message만
    }
}
```

CRUD 동작별 주의:
- **Read 단일** — 데이터 없으면 404. 단, "없음"이 정상인 경우만 200 + `data: null` 허용.
- **Read 목록** — 데이터 없으면 200 + 빈 배열(`data: []`). 404 아님.
- **Update** — 일부만 바꿔도 전체 데이터를 `data`에 담아 반환.
- **Delete** — 204, body 없음. `ResponseEntity<Void>` + `noContent()`.

```java
@DeleteMapping("/{id}")
public ResponseEntity<Void> deleteUser(@PathVariable String id) {
    userService.delete(id);
    return ResponseEntity.noContent().build();   // 204, body 비움
}
```

전역 에러 핸들러:
```java
@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(EntityNotFoundException.class)
    public ResponseEntity<ApiResult<Void>> handleNotFound(EntityNotFoundException e) {
        return ResponseEntity.status(404).body(ApiResult.error(404, e.getMessage()));
    }
}
```

## 5. nullable 처리 (OpenAPI 3.1)

`@Schema(nullable = true)`를 쓰지 않는다. OpenAPI 3.1 출력 모드에서는 nullable 필드가 `type: ["string", "null"]` 배열로 표현된다.

- Java에서 `null`이 될 수 있는 필드는 그냥 객체 타입(`String`, `Integer` 등)으로 두고, `requiredMode`를 지정하지 않으면 optional이 된다.
- 필수가 아닌데 null도 허용해야 하는 의미라면 springdoc 3.1 모드가 알아서 `["type","null"]`로 출력한다. 굳이 `nullable=true`로 강제하지 말 것.
- 출력된 `/v3/api-docs`를 확인해 `nullable: true`가 남아있지 않은지 점검한다.

## 6. enum / format 처리

### enum
가능하면 Java enum 타입으로 표현한다. springdoc이 자동으로 enum 값을 문서화한다.
```java
public enum OrderStatus { PENDING, PAID, SHIPPED, CANCELLED }

@Schema(description = "주문 상태", example = "PAID",
        requiredMode = Schema.RequiredMode.REQUIRED)
OrderStatus status
```
문자열로 받아야만 하는 경우 `@Schema(allowableValues = {"PENDING", "PAID", ...})`로 명시한다.

### format
```java
@Schema(description = "생성 일시", example = "2026-01-15T09:30:00Z", format = "date-time")
String createdAt;

@Schema(description = "사용자 이메일", example = "user@example.com", format = "email")
String email;

@Schema(description = "주문 ID", example = "550e8400-e29b-41d4-a716-446655440000", format = "uuid")
String orderId;
```
`LocalDateTime`/`Instant` 타입이면 springdoc이 `date-time` 포맷을 자동 추론하지만, 명시하면 더 안전하다.

## 7. examples 작성

`@ExampleObject`의 `value`에는 escape된 문자열이 아니라 JSON 텍스트 블록을 그대로 넣는다. example이 여러 개면 의미 있는 이름을 키로 쓴다.

```java
@ApiResponse(responseCode = "200", description = "OK",
        content = @Content(
                schema = @Schema(implementation = UserListResponse.class),
                examples = {
                        @ExampleObject(name = "success", summary = "결과 있음", value = """
                                { "data": [ { "id": "u_1", "name": "홍길동" } ],
                                  "code": 200, "message": "OK" }
                                """),
                        @ExampleObject(name = "emptyResult", summary = "결과 없음", value = """
                                { "data": [], "code": 200, "message": "OK" }
                                """)
                }))
```

키 이름에 `test`, `it_`, 테스트 메서드 경로 같은 것을 넣지 않는다. `success`, `emptyResult`처럼 의미 단위로.

## 8. 자주 나오는 안티패턴

| 안티패턴 | 문제 | 고치는 법 |
|---|---|---|
| `@Operation` 없이 메서드만 작성 | operationId/summary가 메서드명으로 자동 생성 → 규칙 위반 | `@Operation`으로 operationId·summary·description 명시 |
| 하나의 `UserDto`를 요청·응답 겸용 | 요청에만 필요한 필드, 응답에만 필요한 필드가 섞임 | `CreateUserRequest` / `UserResponse`로 분리 |
| `@Schema(nullable = true)` | OpenAPI 3.0 스타일, 규칙상 금지 | 제거하고 3.1 타입 배열 출력에 맡김 |
| `produces = "application/json;charset=UTF-8"` | 불필요한 charset | `application/json`만 |
| `@ApiResponse` 없이 성공만 암묵적 | 4xx/5xx 미정의 | 성공 1개 + 실패 케이스 명시, 공통 에러는 합성 어노테이션 |
| `@PathVariable Long id` + `@Parameter` 없음 | 파라미터 description 누락 | `@Parameter(description=...)` 부착. 단일 리소스는 `{id}` 그대로 OK이고, 계층 부속이면 `{orderId}` 같은 의미 있는 이름 사용 |
| 목록 조회에서 결과 없을 때 404 | 규칙 위반 | 200 + 빈 배열 |
| DELETE가 200 + body 반환 | 204 규칙 위반 | `ResponseEntity.noContent()` |
| 스키마 이름 `UserDTO$1`, `Response_a1b2` | 자동 생성 해시성 이름 | PascalCase + 용도 접미사로 수동 명명 |