---
name: api-reference-rule
description: 사내 API Reference 및 API Response 작성 규칙. Java/Spring Boot, Kotlin/Spring Boot, Python/FastAPI, Python/Django(DRF) 어느 스택이든 REST API 엔드포인트·DTO·응답 바디를 새로 만들거나 리뷰할 때 반드시 사용한다. 경로 네이밍, operationId, 스키마 이름 규칙, 보안 스킴, HTTP 상태 코드 표준 문구, JSend 응답 포맷, 자동 생성 OpenAPI 문서(Swagger/OpenAPI) 작성 규칙을 정의한다. 사용자가 "API 만들어줘", "컨트롤러/라우터 작성", "Swagger 문서", "OpenAPI", "엔드포인트 추가", "DTO/Serializer/Pydantic 모델 추가", "API 리뷰" 같은 요청을 하면 명시적으로 규칙을 언급하지 않아도 이 스킬을 적용한다.
---

# API Reference / Response 작성 Rule (스택 무관)

이 스킬은 사내 API Reference 및 API Response 작성 규칙을 **스택 무관**한 규칙으로 정리한 것이다. 코드 표현(어노테이션·데코레이터·Serializer)은 스택별로 다르므로 `references/{stack}.md`에 분리되어 있다.

규칙의 원문(OpenAPI YAML 전제로 작성된 사내 PDF)은 `original-rules.md`에 보존되어 있다. 규칙의 의도가 모호할 때 참조한다.

## 0. 스택 감지 후 references 로드

작업 시작 전 프로젝트 스택을 감지하고 해당 references 파일을 Read한다.

| 우선순위 | 검사 | 매칭 시 |
|---|---|---|
| 1 | `build.gradle.kts` 존재 또는 `build.gradle`에 `kotlin(` 포함 | `references/kotlin-spring.md` |
| 2 | `pom.xml` 또는 `build.gradle` (Kotlin 아님) | `references/java-spring.md` |
| 3 | `manage.py` 존재, 또는 의존성에 `django` | `references/python-django.md` |
| 4 | 의존성에 `fastapi` | `references/python-fastapi.md` |
| 5 | 매칭 안 됨 / 복수 매칭 / 모노레포 | 사용자에게 한 번 확인 |

**예외 처리**
- **모노레포**: "어느 디렉토리/모듈에서 작업하시나요?" 한 번 묻고 그 하위 트리에서 위 알고리즘 재실행.
- **Spring + Kotlin/Java 혼합 모듈**: 작업 중인 모듈의 소스 확장자(`.kt` vs `.java`)로 판정. 양쪽 다 있으면 사용자 확인.
- **사용자가 명시한 경우** (예: "FastAPI로 만들어줘"): 감지 건너뛰고 명시한 스택 사용.

references 파일을 Read한 뒤 아래 §1~§7 규칙과 함께 적용한다.

## 1. 기본 원칙

1. **자동 생성 결과를 그대로 두지 않는다.** 어노테이션/데코레이터/Serializer 메타데이터를 빠짐없이 의미 있게 단다. 비워두면 클래스명·메서드명으로 빈약한 문서가 자동 생성되는데, 그것을 방치하지 않는다.
2. **OpenAPI 3.1 기준으로 작성한다.** 각 스택의 자동 생성 도구에서 3.1 출력이 켜져 있어야 한다(설정 방법은 references/{stack}.md §0 참고). 3.1에서는 `nullable: true` 대신 타입 배열, JSON Schema 완전 호환, Webhooks 공식 지원, 거의 모든 객체에 `summary` 추가가 가능하다.
3. **컴파일/실행되는 코드가 곧 문서다.** 어노테이션·데코레이터·Serializer 메타가 규칙을 어기면 PR 리뷰에서 잡는다. §7 체크리스트를 사용한다.

## 작업 절차

아래 섹션 번호(§1~§7)는 OpenAPI 문서 구조 순서(info → server → operations → schemas)를 따른다. 실제 코드는 다음 순서로 작성한다.

1. **경로 설계** — §2 (URL·경로 파라미터·쿼리 파라미터 네이밍 확정)
2. **DTO(스키마) 작성** — §5 (요청/응답 분리, 메타데이터 부착)
3. **컨트롤러/라우터 메서드 작성** — §3 (summary·operationId·responses)
4. **응답 바디 구현** — §6 (JSend 포맷·상태 코드)
5. **공통 요소 확인** — §1·§4 (info·securitySchemes)
6. **체크리스트 검증** — §7 (공통) + references/{stack}.md §7 (스택 고유)

스택별 코드 작성법은 references/{stack}.md의 동일 번호 섹션을 본다 (§1~§7은 1:1 대응).

---

## 1. info 블록 (전역 설정)

- **title** — 서비스명 명시
- **description** — Markdown으로 작성. 최소 두 섹션 포함:
  - `### 서비스 소개` — 이 API가 무엇을 하는지 1~3줄
  - `### 인증 방식` — 호출 시 필요한 헤더/토큰 형식. securitySchemes 이름과 사용법을 함께 안내(§4와 연계)
- **version** — Semantic Versioning
  - **Major**: 하위 호환이 깨지는 변경 (필드 삭제, 타입 변경)
  - **Minor**: 하위 호환 유지되는 추가 (새 엔드포인트, Optional 필드 추가)
  - **Patch**: 문서 수정 및 description 보완

코드 예시는 references/{stack}.md §1.

## 2. server / API Path 규칙

**server** — 빌드 환경(dev/staging/prod)에 맞는 server 정보가 있어야 한다.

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

코드 예시는 references/{stack}.md §2.

## 3. 각 Operation (컨트롤러/라우터 메서드)

엔드포인트 하나당 메서드 하나를 권장한다. 각 메서드에 다음을 부착한다.

| 규칙 항목 | 핵심 규칙 |
|---|---|
| tags | 최상위에 사전 정의된 태그 중 하나만 사용. 태그 이름은 kebab-case 또는 단수 명사로 문서 내 일관성 유지. 각 태그에 `name`+`description` 함께 작성. |
| summary | 한 줄 요약, **동사로 시작**, 40자 이내. 예: "사용자 정보 조회" |
| operationId | camelCase, 전역 유일. `getUserById`·`createPost` 형태. 자동 생성값(테스트 클래스명·"클래스명/메서드" 형태)을 그대로 두지 말 것. |
| description | 호출 목적·주의사항·비즈니스 규칙 1~3문장. 빈 문자열 금지. |
| parameters | `name`·`in`·`schema` 필수, `required`는 필요에 따라. description 필수(빈 문자열 금지). 예시(example) 함께 제공. |
| requestBody Content-Type | `application/json`으로. 불필요한 `;charset=UTF-8` 제거. |
| responses | 최소 1개 성공 + 가능한 실패 케이스. 성공 응답에는 반드시 schema 추가. 4xx/5xx 명시. 공통 에러는 재사용 가능한 형태로 묶기. |

코드 예시와 좋은 예/나쁜 예는 references/{stack}.md §3.

## 4. securitySchemes

- 각 스킴에 description 필수 — 인증 토큰 발급 방법, 헤더 포맷, 만료 시간 등.
- 스킴 이름은 camelCase — `bearerAuth`, `apiKeyAuth`, `oauth2Auth`.
- 전역 또는 operation 단위로 `security` 명시. 인증이 필요 없는 엔드포인트는 빈 배열로 비활성화.
- 인증이 적용된 엔드포인트에는 401 응답 정의.
- example·description에 **실제 토큰·시크릿 키를 노출하지 않는다.**
- `info.description`의 "### 인증 방식" 섹션과 연계해 스킴 이름·사용법을 함께 안내(§1).

코드 예시는 references/{stack}.md §4.

## 5. components.schemas (DTO)

- **스키마 이름에 자동 생성 해시 금지** — 사람이 읽을 수 없다.
- **PascalCase + 의미 단위 명사 + 용도 접미사**
  - 요청 바디 → `CreateUserRequest`, `UpdateFaqRequest`
  - 응답 바디 → `UserResponse`, `CartItemListResponse`
  - 내부 재사용 객체 → `CartItem`, `Coupon`
- **동일 자원의 요청/응답 스키마는 분리한다.** 하나의 DTO를 요청·응답에 겸용하지 않는다.
- **property 정의 규칙**

| 항목 | 의무 | 비고 |
|---|---|---|
| type | 필수 | 원시 타입 정의. |
| description | 필수 | 호출 목적·비즈니스 의미·제약사항. |
| example | 권장 | 명확한 예시 값. |
| format | 해당 시 필수 | `date-time`, `email`, `uuid` 등. |
| enum | 해당 시 필수 | 가능한 값 명시. |
| nullable | 사용 금지 | `nullable=true` 쓰지 말 것. OpenAPI 3.1 출력에서 `type: ["string","null"]` 배열로 표현되도록 한다. |
| required | 필수 속성 명시 | 필수 필드를 required로 표기. Bean Validation/Pydantic Field/Serializer required 등과 일관되게. |

코드 예시는 references/{stack}.md §5.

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
4xx, 5xx의 경우 `data`는 optional이다. `code`와 `message`는 필수.
```json
{ "data": { ... }, "code": 400, "message": "..." }
```
공통 에러 응답 핸들러 매핑은 references/{stack}.md §6.

### HTTP Status Code Description (RFC 9110 기준 통일)
응답 코드 description은 상태 코드 숫자와 함께 의미를 적되, 표준 문구를 통일해 사용한다.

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
- 응답 예시 `value`에는 escape된 JSON 문자열이 아니라 그대로의 JSON/객체를 넣는다.
- 한 엔드포인트에 example을 여러 개 둘 경우 의미 있는 키를 사용(`success`, `emptyResult`). 키 이름에 테스트 메소드 경로를 넣지 않는다.

## 7. 공통 PR 체크리스트 (스택 무관)

API를 추가·수정하는 PR에서 아래를 확인한다. 스택 고유 추가 항목은 references/{stack}.md §7 참고.

- [ ] `tags`가 사전 정의된 태그 중 하나이며 kebab-case/단수 명사로 일관되는가?
- [ ] securitySchemes에 사용된 인증 방식이 정의되어 있고, 인증 적용 엔드포인트에 401이 있는가?
- [ ] `summary`가 40자 이내 한 줄 요약이고 동사로 시작하는가?
- [ ] `operationId`가 camelCase·전역 유일이며 자동 생성값이 아닌가?
- [ ] `description`이 비즈니스 맥락을 담고 있고 빈 문자열이 아닌가?
- [ ] 모든 parameter에 description이 작성되어 있는가?
- [ ] 응답 코드별 description이 상태 코드 숫자 + 의미로 되어 있는가?
- [ ] 4xx/5xx 응답이 정의되어 있는가?
- [ ] 파일 업로드를 제외한 requestBody의 미디어 타입이 `application/json`인가(charset 제거)?
- [ ] 참조 스키마 이름이 PascalCase + 의미 있는 이름인가(자동 생성 해시 없음)?
- [ ] 새 DTO property에 description + example + (필요 시) format이 있는가?
- [ ] 필수 property가 required로 등재되어 있고 validation/Field/Serializer와 일관되는가?
- [ ] 요청/응답 스키마가 분리되어 있는가?
- [ ] 응답 바디가 JSend 형식(`data`/`code`/`message`)을 따르는가?
- [ ] `nullable=true` 대신 OpenAPI 3.1 타입 배열로 표현되는가?
- [ ] example·description에 실제 토큰·시크릿이 노출되지 않는가?