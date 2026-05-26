# Python + FastAPI — API Reference 작성 매핑

SKILL.md §1~§7 규칙을 Python + FastAPI에서 어떻게 코드로 표현하는지 매핑한다. **SKILL.md를 먼저 읽었다고 가정한다.**

## 0. 사전 준비

**의존성** (`pyproject.toml` 예시)
```toml
[project]
dependencies = [
    "fastapi>=0.110",
    "pydantic>=2.5",
    "uvicorn[standard]",
]
```

**OpenAPI 3.1 출력** — FastAPI 0.99 이상은 기본 3.1 출력. 별도 설정 불필요. 확인은 `/openapi.json` 응답의 `"openapi": "3.1.x"`.

**자동 문서 엔드포인트**
- OpenAPI JSON: `/openapi.json`
- Swagger UI: `/docs`
- ReDoc: `/redoc`

## 1. info 블록 표현 방법

`FastAPI()` 초기화 인자로 전달. description은 Markdown.

```python
from fastapi import FastAPI

app = FastAPI(
    title="User Service API",
    version="1.2.0",
    description="""
### 서비스 소개
사용자 계정 및 프로필을 관리하는 API.

### 인증 방식
- 모든 API는 JWT 인증 필요 (`bearerAuth`)
- `Authorization: Bearer {token}` 헤더 필수
- 토큰 만료 시 401 응답, 갱신은 `/auth/refresh` 호출
    """,
)
```

서버 환경별 정보는 `servers=[{"url": "..."}]` 인자로.

## 2. server / 라우팅 표현 방법

`APIRouter`로 prefix를 잡고, path parameter는 SKILL.md §2 규칙대로 작성. **path parameter 이름은 URL 표기를 따르므로 부속 리소스는 camelCase**(`orderId`).

```python
from fastapi import APIRouter

router = APIRouter(prefix="/commerce/user-service-admin/api/v1/users", tags=["users"])

@router.get("/{id}/orders/{orderId}")
def get_order(id: str, orderId: str) -> ApiResponseBody[OrderResponse]:
    ...
```

> Python 함수 파라미터 이름이 camelCase가 되는 점은 PEP 8과 충돌하나, URL 규칙(§2) 일관성을 우선한다. `Annotated`로 alias를 쓸 수도 있지만 통일을 위해 단순 camelCase 권장.

## 3. Operation 메타데이터 표현 방법

| SKILL.md 규칙 | FastAPI 표현 |
|---|---|
| tags | `@router.get(..., tags=["users"])` 또는 `APIRouter(tags=[...])` |
| summary | `@router.get(..., summary="사용자 정보 조회")` |
| operationId | `@router.get(..., operation_id="getUserById")` — **반드시 명시** (미지정 시 함수명+경로 기반 자동 생성) |
| description | `@router.get(..., description="...")` 또는 함수 docstring |
| parameters | `Annotated[str, Path(description="...", example="...")]` |
| requestBody Content-Type | Pydantic 모델 인자 → 기본 `application/json` (charset 없음) |
| responses | `responses={404: {"model": ApiResponseBody[None], "description": "Not Found"}, ...}` + `response_model=` |

### 좋은 예 / 나쁜 예

```python
# O 좋은 예
from typing import Annotated
from fastapi import Path

@router.get(
    "/{id}",
    operation_id="getUserById",
    summary="사용자 정보 조회",
    description="id로 단일 사용자를 조회한다. 탈퇴한 사용자는 404를 반환한다.",
    response_model=ApiResponseBody[UserResponse],
    responses={
        404: {"model": ApiResponseBody[None], "description": "Not Found"},
    },
)
def get_user_by_id(
    id: Annotated[str, Path(description="조회할 사용자의 ID")],
) -> ApiResponseBody[UserResponse]:
    user = user_service.find_by_id(id)
    return ApiResponseBody.ok(user)
```

```python
# X 나쁜 예
@router.get("/{id}")                      # operation_id 없음, summary 없음, response_model 없음
def get(id: str):                          # 함수 docstring 없음, Path description 없음
    return user_service.find_by_id(id)     # JSend wrapping 없음
```

## 4. securitySchemes 표현 방법

FastAPI는 `security_schemes`를 보안 의존성(`HTTPBearer`, `APIKeyHeader`, `OAuth2AuthorizationCodeBearer`)으로 자동 생성한다. description은 의존성 인스턴스에 전달.

```python
from fastapi import Depends
from fastapi.security import HTTPBearer, HTTPAuthorizationCredentials

bearer_auth = HTTPBearer(
    scheme_name="bearerAuth",
    description=(
        "JWT 기반 인증. `Authorization: Bearer {token}` 헤더로 전달. "
        "토큰은 `/auth/login`에서 발급."
    ),
    bearerFormat="JWT",
)

# 전역 기본 인증
app = FastAPI(dependencies=[Depends(bearer_auth)])

# 인증 불필요 엔드포인트는 별도 라우터에서 dependencies를 비우거나 override.
public_router = APIRouter()
@public_router.get("/health")
def health() -> str: return "OK"
```

## 5. DTO/스키마 표현 방법

- **Pydantic v2 `BaseModel`** 사용. 요청/응답 분리.
- 필드 메타데이터는 `Field(description=..., examples=[...], json_schema_extra=...)`.
- nullable은 `str | None`로 표현. Pydantic v2는 OpenAPI 3.1 `type: ["string","null"]`로 출력.
- format은 적절한 Pydantic 타입(`EmailStr`, `UUID4`, `datetime` 등) 사용.

```python
# O 요청/응답 분리, 메타데이터 완비
from pydantic import BaseModel, EmailStr, Field
from datetime import datetime
from uuid import UUID

class CreateUserRequest(BaseModel):
    """사용자 생성 요청"""
    email: EmailStr = Field(description="사용자 이메일", examples=["user@example.com"])
    name: str = Field(description="표시 이름", examples=["홍길동"])

class UserResponse(BaseModel):
    """사용자 응답"""
    id: UUID = Field(description="사용자 ID",
                     examples=["550e8400-e29b-41d4-a716-446655440000"])
    email: EmailStr = Field(description="사용자 이메일", examples=["user@example.com"])
    deleted_at: datetime | None = Field(
        default=None,
        description="탈퇴 일시 (탈퇴 안 한 경우 null)",
    )
```

```python
# X 자동 이름·메타데이터 없음·요청 응답 겸용
class UserDto(BaseModel):                 # 용도 접미사 없음
    email: str                              # description/examples 없음
    # CreateUser와 Response 겸용
```

## 6. JSend 응답 바디 구현 방법

**제네릭 wrapper** (Pydantic v2):

```python
from typing import Generic, TypeVar
from pydantic import BaseModel

T = TypeVar("T")

class ApiResponseBody(BaseModel, Generic[T]):
    data: T | None = None
    code: int
    message: str | None = None

    @classmethod
    def ok(cls, data: T) -> "ApiResponseBody[T]":
        return cls(data=data, code=200, message="OK")

    @classmethod
    def error(cls, code: int, message: str, data: T | None = None) -> "ApiResponseBody[T | None]":
        # 4xx/5xx에서 data는 optional — 검증 오류 상세 등 추가 정보가 필요할 때 인자로 전달
        return cls(data=data, code=code, message=message)
```

**컨트롤러 사용**: §3 좋은 예 참고.

**204 No Content (Delete)** — `status_code=204` + return None:
```python
from fastapi import status

@router.delete("/{id}", status_code=status.HTTP_204_NO_CONTENT)
def delete_user(id: str) -> None:
    user_service.delete(id)
```

**공통 에러 응답** — `@app.exception_handler`로 일원화:
```python
from fastapi import Request
from fastapi.responses import JSONResponse

class EntityNotFoundError(Exception):
    pass

@app.exception_handler(EntityNotFoundError)
async def not_found_handler(request: Request, exc: EntityNotFoundError):
    return JSONResponse(
        status_code=404,
        content=ApiResponseBody.error(404, str(exc)).model_dump(),
    )
# 400, 401, 403, 409, 500 ...
```

## 7. FastAPI 고유 PR 체크리스트

SKILL.md §7 공통 체크리스트에 **추가**로 다음을 확인한다.

- [ ] 모든 라우트에 `operation_id`가 명시되어 있는가? (자동 생성값 금지)
- [ ] 모든 라우트에 `response_model=ApiResponseBody[T]`가 명시되어 있는가?
- [ ] 비-200 성공 응답(201, 202, 204)은 `status_code=...`로 명시되어 있는가?
- [ ] 4xx/5xx는 `responses=` 인자 + `@app.exception_handler`로 모두 처리되는가?
- [ ] Pydantic 모델이 `BaseModel` 기반이고 v2 `Field(...)`로 메타데이터를 작성했는가?
- [ ] nullable이 `T | None` 또는 `Optional[T]`로 표현되었고 별도 `nullable=True`를 쓰지 않았는가?
- [ ] `EmailStr`/`UUID4`/`datetime` 등 적절한 Pydantic 타입으로 format이 자동 추론되는가?
