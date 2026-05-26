# 원문 규칙 (API Reference 작성 Rule / API Response 작성 Rule)

> Rule Version: 1.0 / OpenAPI specification v3.1.0
> 이 문서는 사내 규칙 PDF의 원문(OpenAPI YAML 전제)을 보존한 것이다. SKILL.md는 이 규칙의 스택 무관 요약이고, references/{stack}.md는 스택별 코드 매핑이다. 규칙의 원래 의도가 모호할 때 이 문서를 참조한다.

## 목차
- [API Reference 작성 Rule](#api-reference-작성-rule)
- [API Response 작성 Rule](#api-response-작성-rule)

---

# API Reference 작성 Rule

## 0. 기본 원칙
- OpenAPI specification v3.1.0을 따른다.
- 자동 생성 결과를 그대로 커밋하지 않는다.

### 3.0.1 과 3.1.0 차이
| 특성 | OpenAPI 3.0.1 | OpenAPI 3.1.0 |
|---|---|---|
| JSON Schema | 불완전한 호환 | 완전 호환 |
| Webhooks | 지원 불가(Callback만 지원) | 공식 지원(최상위 객체) |
| Null 처리 | `nullable: true` 속성 사용 | `type: [type, "null"]` 배열 방식 |
| 설명 | 제한적인 Summary 필드 | 거의 모든 객체에 Summary 추가 |

## 1. info 블록
- **title** — 서비스명 명시
- **description** — markdown으로 작성 필요
  - `### 서비스 소개` : 이 API가 무엇을 하는지 1~3줄
  - `### 인증 방식` : 호출 시 필요한 헤더/토큰 형식
- **version** — Semantic Versioning
  - Major : 하위 호환이 깨지는 변경(필드 삭제, 타입 변경 등)
  - Minor : 하위 호환 유지되는 추가(새 엔드포인트, Optional 필드 추가)
  - Patch : 문서 수정 및 Description 보완

## 2. server 블록
- 빌드 환경에 맞는 server 정보가 있어야 한다.

## 3. tags 블록
- 엔드포인트에서 사용하는 모든 태그는 최상위 tags 배열에 사전 정의한다.
- 각 태그에는 name과 description을 함께 작성한다.
- 태그 이름은 kebab-case 또는 단수 명사 통일(한 문서 내에서 일관성).

## 4. API Path 규칙
- 기본 구조 : `/{domain}/{service-role}/api/{version}/{resource}` 형태로 작성한다.
- 리소스 네이밍 규칙
  - 복수형 명사 사용 — `/users` (O), `/user` (X)
  - kebab-case 사용 — `/order-items` (O), `/orderItems` (X), `/order_items` (X)
  - 동사 사용 금지 — `/users/{id}` (O), `/getUsers/{id}` (X)
  - 계층 구조 표현 : 3단계 이상 중첩 지양(가독성, 유지보수성 저하) — `/users/{id}/orders/{orderId}`
- Path Parameter 규칙
  - 단일 리소스(경로의 첫 식별자)는 `{id}`를 사용한다. — `/tutorials/{id}`, `/users/{id}`
    - path prefix(`/users/`)가 이미 도메인을 명시하므로 `{id}`만으로 충분하고, 응답 바디의 `id` 필드와 명명이 자연스럽게 일치한다.
  - 계층 구조에서 다른(부속) 리소스를 참조할 때는 camelCase로 의미 있는 이름을 사용한다. — `/users/{id}/orders/{orderId}`, `/users/{id}/orders/{orderId}/items/{itemId}`
  - 동일 리소스 내에서 일관된 명명을 유지한다. (예: `{userId}`를 한 번 정했으면 모든 곳에서 동일하게 사용)
- Query Parameter 규칙
  - camelCase 사용
- 버전 정책 관리
  - URL Path 방식 사용 — `/api/v1/resource`
  - Major 버전만 URL에 표기 — v1, v2
  - Minor.Patch는 OpenAPI `info.version`에서 관리
  - 하위 호환이 깨지는 변경은 Major 버전 상향

## 5. 각 Operation (path.{path}.{method})
- 엔드포인트 하나당 권장

| 필드 | Rule |
|---|---|
| tags | 최상위에 정의된 태그 중 하나 |
| summary | 한 줄 요약, 동사로 시작 (예시: 사용자 정보 조회) |
| operationId | camelCase, 전역 유일. 권장: `getUserById`, `createPost` 형태의 camelCase. 테스트 클래스명 제거, 클래스명+슬래시 형태 제거 |
| parameters | `name`, `in`, `schema` 필수, `required`는 필요에 따라. description: 호출 목적·주의사항·비즈니스 규칙 1~3문장, 빈 문자열 금지. `schema.example`을 가능하면 함께 제공 |
| requestBody의 Content-Type | Content-Type에 불필요한 charset 제거 (예: `application/json;charset=UTF-8` → `application/json`) |
| response → description | 최소 1개 성공 + 가능한 실패 케이스. 성공 응답에는 반드시 `content.schema` 추가. 실패 응답을 최소한으로 명시 — 400(요청 형식 오류), 401(인증 실패), 404(리소스 없음), 500(서버 오류) 등. 공통 에러 응답은 `components.responses`로 빼서 `$ref`로 재사용 |

response 예시:
```yaml
responses:
  '400':
    $ref: '#/components/responses/BadRequest'
    description: 사용자 ID 형식이 잘못된 경우  # 3.1.0에서 가능
```

## 6. components.schemas
- 스키마 이름에 자동 생성 해시 금지 → 사람이 읽을 수 없음
- PascalCase + 의미 단위 명사, 접미사로 용도 명시
  - 요청 바디 → `CreateUserRequest`, `UpdateFaqRequest`
  - 응답 바디 → `UserResponse`, `CartItemListResponse`
  - 내부 재사용 객체 → `CartItem`, `Coupon`
- 동일 자원에 대한 요청/응답 스키마는 분리한다.
- required 배열 : 객체의 필수 속성은 required 배열에 명시
- property 정의

| 항목 | 의무 | 비고 |
|---|---|---|
| type | 필수 | 원시 타입 정의 시 필수 |
| description | 필수 | 호출 목적, 비즈니스 의미, 제약사항 있을 경우 작성 |
| example(s) | 권장 | examples로 권장 |
| format | 해당 시 필수 | date-time, email, uuid 등 |
| enum | 해당 시 필수 | 가능한 값 명시 |
| nullable | 사용 금지 | type 배열로 표현: `type: ["string", "null"]` |

## 7. securitySchemes
- 필수 항목
  - 각 schema에 description 필수(인증 토큰 발급 방법, 헤더 포맷, 만료 시간 등)
  - scheme 이름은 camelCase(`bearerAuth`, `apiKeyAuth`, `oauth2Auth`)
  - 전역 또는 operation 단위로 security 명시
  - 엔드포인트 단위 오버라이드: 인증이 필요 없는 경우는 빈 배열로 비활성화
  - 인증이 적용된 엔드포인트에 401 응답 정의
  - example 및 description에 실제 토큰 및 시크릿 키 노출하지 않음
  - info.description과 연계 : info 블록의 "### 인증 방식" 섹션에 securitySchemes 이름과 사용법을 함께 안내

securitySchemes 예시:
```yaml
components:
  securitySchemes:
    bearerAuth:
      type: http
      scheme: bearer
      bearerFormat: JWT
      description: |
        JWT 기반 인증.
        `Authorization: Bearer {token}` 헤더로 전달.
        토큰은 `/auth/login` 엔드포인트에서 발급.

    apiKeyAuth:
      type: apiKey
      in: header
      name: X-API-Key
      description: |
        서버 간 통신용 API Key.
        관리자 콘솔에서 발급받아 사용.

    oauth2Auth:
      type: oauth2
      description: OAuth 2.0 Authorization Code Flow
      flows:
        authorizationCode:
          authorizationUrl: https://auth.example.com/oauth/authorize
          tokenUrl: https://auth.example.com/oauth/token
          refreshUrl: https://auth.example.com/oauth/refresh
          scopes:
            read:user: 사용자 정보 조회 권한
            write:user: 사용자 정보 수정 권한
            admin: 관리자 권한

# 전역 기본 인증 (모든 엔드포인트에 적용)
security:
  - bearerAuth: []
```

## 8. examples - 응답 예시 작성
- 응답 examples에는 value에 escape된 JSON 문자열이 아니라 YAML/JSON Object 그대로 넣는다.
- 한 엔드포인트에 example을 여러 개 둘 경우 의미 있는 키를 사용(`success`, `emptyResult`).
  - 키 이름에 테스트 메소드 경로 제거

## Checklist
- [ ] tags가 최상위 tags에 사전 정의 되어 있는가?
- [ ] securitySchemes에 사용된 인증 방식이 정의되어 있는가?
- [ ] summary가 40자 이내 한 줄 요약인가?
- [ ] description이 비즈니스 맥락을 담고 있는가?
- [ ] 모든 parameters.description이 작성되어 있는가?
- [ ] 응답 코드별 description이 상태코드 숫자와 함께 의미 설명으로 되어 있는가?
- [ ] 4xx/5xx 응답이 정의되어 있는가?
- [ ] 파일 업로드를 제외한 requestBody.content의 미디어 타입이 application/json으로 되어 있는가?(charset 삭제)
- [ ] 참조하는 스키마 이름이 PascalCase + 의미 있는 이름인가?
- [ ] 새 스키마의 property에 description + example(s) + (필요 시) format이 있는가?
- [ ] 필수 property가 required에 등재되어 있는가?

---

# API Response 작성 Rule

## 0. 기본 원칙
- 기본 규격은 JSend 형식을 따른다. (omniti-labs/jsend)

## 1. Response Header
- Content-Type : `application/json`

## 2. Response Body (Default)
```json
{
  "data": {
    ...
  },
  "code": 200,
  "message": "xxxxxx"
}
```
- payload : HTTP 상태 코드 2xx에서는 mandatory이고 나머지 HTTP 상태코드에서는 optional
- code, message : HTTP 상태 코드와 상관없이 필수값, 값이 없을 경우 null로 설정한다.

### CRUD API Response
- **Create** : default response body 사용
- **Read**
  - default response body 사용
  - GET method 등의 데이터 조회 요청 시 데이터가 없을 때
    - 단일 데이터(예: `GET /users/{id}`)이면 HTTP 상태값은 404
      - 비즈니스에 따라 200에 null 값 허용 가능. (예: `GET /users/me/active-subscription` - 구독 없음이 정상 상태인 경우)
    - 목록 데이터(예: 검색 API)이면 HTTP 상태값은 200에 빈 배열
- **Update** : 컨텐츠 내용 중 일부분만 변경해도 response에 컨텐츠 전체 데이터를 표시한다.
- **Delete** : 아래 Response Body(204) 내용을 따른다.

### Response Body (204)
- 204는 DELETE method의 성공값으로만 사용하며 No Content이기 때문에 Response body는 빈 값으로 반환한다. (RFC 2616: HTTP/1.1)

### Response Body (4xx, 5xx)
```json
{
  "data": {
    ...
  },
  "code": "4xx or 5xx",
  "message": "XXXXX"
}
```
- 4xx, 5xx의 경우 data 는 optional 이다.

### Response data 공통사항
- id, name과 같이 여러 도메인에서 비슷하게 사용되는 값들은 도메인에 맞게 사용하지 않고, 일반적인 id, name으로 설정한다.

## 3. HTTP Status Code Description Rule
- RFC 9110: HTTP Semantics 기준으로 문구를 통일한다.
- 일반적으로 사용하는 HTTP Status Code에 대한 Description은 아래와 같이 정의한다.

| HTTP Status Code | Description |
|---|---|
| 200 | OK |
| 201 | Created |
| 202 | Accepted |
| 204 | No Content |
| 400 | Bad Request |
| 401 | Unauthorized |
| 403 | Forbidden |
| 404 | Not Found |
| 405 | Method Not Allowed |
| 409 | Conflict |
| 500 | Internal Server Error |
| 502 | Bad Gateway |
| 503 | Service Unavailable |
| 504 | Gateway Timeout |