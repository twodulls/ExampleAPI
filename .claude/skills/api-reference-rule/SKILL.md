---
name: api-reference-rule
description: 사내 API Reference 및 API Response 작성 규칙. Spring Boot 컨트롤러에 springdoc-openapi/Swagger 어노테이션(@Operation, @Schema, @ApiResponse, @Parameter, @Tag 등)을 달거나, REST API 엔드포인트/DTO/응답 바디를 새로 만들거나 리뷰할 때 반드시 사용한다. API 경로 네이밍, operationId, 스키마 이름 규칙, 보안 스킴, HTTP 상태 코드 표준 문구, JSend 응답 포맷 등을 다룬다. 사용자가 "API 만들어줘", "컨트롤러 작성", "Swagger 문서", "OpenAPI", "엔드포인트 추가", "DTO 추가", "API 리뷰" 같은 요청을 하면 명시적으로 규칙을 언급하지 않아도 이 스킬을 적용한다.
---

# API Reference / Response 작성 Rule (어노테이션 기반)

이 스킬은 사내 API Reference 및 API Response 작성 규칙을 **Spring Boot 컨트롤러 어노테이션**으로 구현하기 위한 가이드다.

개발팀은 OpenAPI 명세 파일을 손으로 쓰지 않고 `springdoc-openapi`(Swagger) 어노테이션으로 작성하며, 빌드 시 OpenAPI 3.1 문서가 자동 생성된다.

원문 규칙은 OpenAPI YAML을 직접 작성하는 전제로 쓰여 있다.

이 스킬은 그 규칙의 **의도**를 어노테이션 작성으로 옮긴 것이다.

규칙 자체가 궁금하면 `original-rules.md`, 규칙→어노테이션 변환 코드 예시가 더 필요하면 `spring-mapping.md`를 읽는다.

## 0. 기본 원칙

1. **자동 생성 결과를 그대로 두지 않는다.** 어노테이션 기반에서 이 원칙의 실천은 "생성된 YAML을 손보는 것"이 아니라 **어노테이션을 빠짐없이 의미 있게 다는 것**이다. 어노테이션이 없으면 springdoc이 클래스명·메서드명으로 빈약한 문서를 자동 생성하는데, 그것을 방치하지 않는다.
2. **OpenAPI 3.1 기준으로 작성한다.** springdoc 설정에서 3.1 출력이 켜져 있어야 한다(`springdoc.api-docs.version=openapi_3_1`). 3.1에서는 `nullable: true` 대신 타입 배열, JSON Schema 완전 호환, Webhooks 공식 지원, 거의 모든 객체에 `summary` 추가가 가능하다.
3. **컴파일되는 코드가 곧 문서다.** 어노테이션 값이 규칙을 어기면 PR 리뷰에서 잡는다. 아래 체크리스트를 리뷰에 사용한다.

## 작업 절차

아래 섹션 번호(1~7)는 OpenAPI 문서 구조 순서(info → server → operations → schemas)를 따른다. 실제 코드는 다음 순서로 작성한다.

1. **경로 설계** — [server / API Path 규칙](#2-server--api-path-규칙)으로 URL·경로 파라미터·쿼리 파라미터 네이밍 확정
2. **DTO(스키마) 작성** — [components.schemas (DTO)](#5-componentsschemas-dto)로 요청/응답 DTO 클래스를 분리하고 `@Schema` 부착
3. **컨트롤러 메서드 작성** — [각 Operation (컨트롤러 메서드)](#3-각-operation-컨트롤러-메서드)으로 `@Operation`·`@Parameter`·`@ApiResponse` 부착
4. **응답 바디 구현** — [API Response 작성 Rule](#6-api-response-작성-rule)로 JSend 포맷·상태 코드에 맞춰 반환 객체 구현
5. **공통 요소 확인** — [info 블록 (전역 설정)](#1-info-블록-전역-설정)·[securitySchemes](#4-securityschemes)로 전역 설정 점검
6. **체크리스트 검증** — [PR 코드리뷰 체크리스트](#7-pr-코드리뷰-체크리스트)로 PR 전 자가 점검

---

## 1. info 블록 (전역 설정)

`OpenAPI` Bean 또는 `application.yml`의 springdoc 설정에서 작성한다.

- **title** — 서비스명 명시
- **description** — Markdown으로 작성. 최소 두 섹션 포함:
  - `### 서비스 소개` — 이 API가 무엇을 하는지 1~3줄
  - `### 인증 방식` — 호출 시 필요한 헤더/토큰 형식. securitySchemes 이름과 사용법을 함께 안내([securitySchemes](#4-securityschemes)와 연계)
- **version** — Semantic Versioning
  - **Major**: 하위 호환이 깨지는 변경 (필드 삭제, 타입 변경)
  - **Minor**: 하위 호환 유지되는 추가 (새 엔드포인트, Optional 필드 추가)
  - **Patch**: 문서 수정 및 description 보완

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

## 2. server / API Path 규칙

**server** — 빌드 환경(dev/staging/prod)에 맞는 server 정보가 있어야 한다. `OpenAPI` Bean에 `.servers(...)`로 설정하거나 프로파일별로 관리한다.

**기본 경로 구조** — `/{domain}/{service-role}/api/{version}/{resource}`

**리소스 네이밍**

| 규칙 | O | X |
|---|---|---|
| 복수형 명사 | `/users` | `/user` |
| kebab-case | `/order-items` | `/orderItems`, `/order_items` |
| 동사 금지 | `/users/{id}` | `/getUsers/{id}` |
| 3단계 이상 중첩 지양 | `/users/{id}/orders/{orderId}` | 더 깊은 중첩 |

**Path Parameter**
- **단일 리소스(경로의 첫 식별자)는 `{id}`를 사용한다.** — `/tutorials/{id}`, `/users/{id}`. path prefix(`/users/`)가 이미 도메인을 명시하므로 `{id}`만으로 충분하고, 응답 바디의 `id` 필드와 명명이 자연스럽게 일치한다.
- **계층 구조에서 다른(부속) 리소스를 참조할 때는 camelCase로 의미 있는 이름을 사용한다.** — `/users/{id}/orders/{orderId}`, `/users/{id}/orders/{orderId}/items/{itemId}`.
- **동일 리소스 내에서 일관된 명명을 유지한다.** (예: `{userId}`를 한 번 정했으면 모든 곳에서 동일하게 사용)

**Query Parameter** — camelCase.

**버전 정책** — URL Path 방식(`/api/v1/resource`), Major 버전만 URL에 표기(`v1`, `v2`), Minor·Patch는 `info.version`에서 관리, 하위 호환이 깨지면 Major 상향.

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

## 3. 각 Operation (컨트롤러 메서드)

엔드포인트 하나당 메서드 하나를 권장한다. 각 메서드에 다음을 부착한다.

### 규칙 → 어노테이션 매핑

| 규칙 항목 | 어노테이션 | 핵심 규칙 |
|---|---|---|
| tags | `@Tag`(클래스 레벨) | 최상위에 사전 정의된 태그 중 하나만 사용. 태그 이름은 kebab-case 또는 단수 명사로 문서 내 일관성 유지. 각 태그에 `name`+`description` 함께 작성. |
| summary | `@Operation(summary=...)` | 한 줄 요약, **동사로 시작**, 40자 이내. 예: "사용자 정보 조회" |
| operationId | `@Operation(operationId=...)` | camelCase, 전역 유일. `getUserById`·`createPost` 형태. springdoc 자동 생성값(테스트 클래스명·"클래스명/메서드" 형태)을 그대로 두지 말 것. |
| description | `@Operation(description=...)` | 호출 목적·주의사항·비즈니스 규칙 1~3문장. 빈 문자열 금지. |
| parameters | `@Parameter` | `name`·`in`·`schema` 필수, `required`는 필요에 따라. description 필수(빈 문자열 금지). `@Schema(example=...)`로 예시 함께 제공. |
| requestBody Content-Type | `@RequestBody` + `consumes` | `application/json`으로. 불필요한 `;charset=UTF-8` 제거. |
| responses | `@ApiResponse` | 최소 1개 성공 + 가능한 실패 케이스. 성공 응답에는 반드시 `content`/`schema` 추가. 4xx/5xx 명시. 공통 에러는 `@ApiResponse`를 합성 커스텀 어노테이션으로 묶어 재사용. |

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
    @PathVariable String id) { }           // @Parameter/description 없음
                                           // @ApiResponse 전혀 없음
```

## 4. securitySchemes

- 각 스킴에 description 필수 — 인증 토큰 발급 방법, 헤더 포맷, 만료 시간 등.
- 스킴 이름은 camelCase — `bearerAuth`, `apiKeyAuth`, `oauth2Auth`.
- 전역 또는 operation 단위로 `security` 명시. 인증이 필요 없는 엔드포인트는 빈 배열로 비활성화.
- 인증이 적용된 엔드포인트에는 401 응답 정의.
- example·description에 **실제 토큰·시크릿 키를 노출하지 않는다.**
- `info.description`의 "### 인증 방식" 섹션과 연계해 스킴 이름·사용법을 함께 안내([info 블록 (전역 설정)](#1-info-블록-전역-설정)).

```java
// 1번의 apiInfo() Bean에 .components(...)·.addSecurityItem(...)을 합쳐 하나의 Bean으로 작성한다.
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

// 인증 불필요한 엔드포인트만 오버라이드
@SecurityRequirements({})
@GetMapping("/health")
public ResponseEntity<String> health() { ... }
```

## 5. components.schemas (DTO)

- **스키마 이름에 자동 생성 해시 금지** — 사람이 읽을 수 없다.
- **PascalCase + 의미 단위 명사 + 용도 접미사**
  - 요청 바디 → `CreateUserRequest`, `UpdateFaqRequest`
  - 응답 바디 → `UserResponse`, `CartItemListResponse`
  - 내부 재사용 객체 → `CartItem`, `Coupon`
- **동일 자원의 요청/응답 스키마는 분리한다.** 하나의 DTO를 요청·응답에 겸용하지 않는다.
- **property 정의 규칙**

| 항목 | 의무 | 어노테이션 / 비고 |
|---|---|---|
| type | 필수 | 원시 타입은 필드 타입으로 자동. |
| description | 필수 | `@Schema(description=...)` — 호출 목적·비즈니스 의미·제약사항. |
| example | 권장 | `@Schema(example=...)`. |
| format | 해당 시 필수 | `@Schema(format="date-time"\|"email"\|"uuid")`. |
| enum | 해당 시 필수 | enum 타입으로 표현하거나 `@Schema(allowableValues=...)`. |
| nullable | 사용 금지 | `nullable=true` 쓰지 말 것. OpenAPI 3.1 출력에서 `type: ["string","null"]` 배열로 표현되도록 한다. 어노테이션 레벨에서 어떻게 자동 변환되는지는 `spring-mapping.md`의 "5. nullable 처리 (OpenAPI 3.1)" 참고. |
| required | 필수 속성 명시 | `@Schema(requiredMode = Schema.RequiredMode.REQUIRED)` 또는 클래스 레벨 `requiredProperties`. Bean Validation(`@NotNull` 등)과 일관되게. |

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
public class UserDto1a2b3c { // 해시성 이름
  public String email;     // description/example 없음
  // CreateUser와 Response를 한 클래스로 겸용
}
```

## 6. API Response 작성 Rule

### 기본 원칙
응답 규격은 **JSend 형식**을 따른다(omniti-labs/jsend). Response Header의 `Content-Type`은 `application/json`.

### Response Body (기본)
```json
{ "data": { ... }, "code": 200, "message": "..." }
```
- `data`(payload) — 2xx에서는 필수, 그 외 상태 코드에서는 선택.
- `code`, `message` — HTTP 상태 코드와 무관하게 항상 필수값. 값이 없으면 `null`로 설정.
- `id`, `name`처럼 여러 도메인에서 비슷하게 쓰이는 값은 도메인 접두사 없이 일반적인 `id`, `name`으로 둔다.

### CRUD별 규칙
- **Create** — 기본 response body 사용.
- **Read** — 기본 response body 사용. 데이터가 없을 때:
  - 단일 데이터(`GET /users/{id}`) → HTTP `404`. 단, 비즈니스상 "없음"이 정상이면 `200` + `null` 허용(예: `GET /users/me/active-subscription`).
  - 목록 데이터(검색 API) → HTTP `200` + 빈 배열.
- **Update** — 일부만 변경해도 response에 컨텐츠 전체 데이터를 반환.
- **Delete** — 204 규칙을 따른다.

### Response Body (204)
`204`는 DELETE 성공값으로만 사용하며 No Content이므로 body는 빈 값으로 반환한다.

### Response Body (4xx, 5xx)
`data` 없이 `code`와 `message`로 구성한다.
```json
{ "code": 400, "message": "..." }
```
공통 에러 응답은 `@RestControllerAdvice` + 공통 `@ApiResponse` 합성 어노테이션으로 빼서 재사용한다. 구체적인 합성 어노테이션 작성 예시는 `spring-mapping.md`의 "3. 공통 에러 응답 재사용" 참고.

### HTTP Status Code Description (RFC 9110 기준 통일)
`@ApiResponse`의 `description`은 상태 코드 숫자와 함께 의미를 적되, 표준 문구를 통일해 사용한다.

| Code | Description | Code | Description |
|---|---|---|---|
| 200 | OK | 404 | Not Found |
| 201 | Created | 405 | Method Not Allowed |
| 202 | Accepted | 409 | Conflict |
| 204 | No Content | 500 | Internal Server Error |
| 400 | Bad Request | 502 | Bad Gateway |
| 401 | Unauthorized | 503 | Service Unavailable |
| 403 | Forbidden | 504 | Gateway Timeout |

### examples (응답 예시)
- `@ExampleObject`의 `value`에는 escape된 JSON 문자열이 아니라 그대로의 JSON/객체를 넣는다.
- 한 엔드포인트에 example을 여러 개 둘 경우 의미 있는 키를 사용(`success`, `emptyResult`). 키 이름에 테스트 메소드 경로를 넣지 않는다.

## 7. PR 코드리뷰 체크리스트

API를 추가·수정하는 PR에서 아래를 확인한다.

- [ ] `@Tag`가 사전 정의된 태그 중 하나이며 kebab-case/단수 명사로 일관되는가?
- [ ] securitySchemes에 사용된 인증 방식이 정의되어 있고, 인증 적용 엔드포인트에 401이 있는가?
- [ ] `summary`가 40자 이내 한 줄 요약이고 동사로 시작하는가?
- [ ] `operationId`가 camelCase·전역 유일이며 자동 생성값이 아닌가?
- [ ] `description`이 비즈니스 맥락을 담고 있고 빈 문자열이 아닌가?
- [ ] 모든 `@Parameter`에 description이 작성되어 있는가?
- [ ] 응답 코드별 description이 상태 코드 숫자 + 의미로 되어 있는가?
- [ ] 4xx/5xx 응답이 정의되어 있는가?
- [ ] 파일 업로드를 제외한 requestBody의 미디어 타입이 `application/json`인가(charset 제거)?
- [ ] 참조 스키마 이름이 PascalCase + 의미 있는 이름인가(자동 생성 해시 없음)?
- [ ] 새 DTO property에 description + example + (필요 시) format이 있는가?
- [ ] 필수 property가 required로 등재되어 있고 Bean Validation과 일관되는가?
- [ ] 요청/응답 스키마가 분리되어 있는가?
- [ ] 응답 바디가 JSend 형식(`data`/`code`/`message`)을 따르는가?
- [ ] `nullable=true` 대신 OpenAPI 3.1 타입 배열로 표현되는가?
- [ ] example·description에 실제 토큰·시크릿이 노출되지 않는가?