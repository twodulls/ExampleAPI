# Python + Django (DRF) — API Reference 작성 매핑

SKILL.md §1~§7 규칙을 Django REST Framework + drf-spectacular에서 어떻게 코드로 표현하는지 매핑한다. **SKILL.md를 먼저 읽었다고 가정한다.**

## 0. 사전 준비

**의존성** (`requirements.txt`)
```text
Django>=4.2
djangorestframework>=3.14
drf-spectacular>=0.27
```

**`settings.py`**
```python
INSTALLED_APPS = [
    # ...
    "rest_framework",
    "drf_spectacular",
]

REST_FRAMEWORK = {
    "DEFAULT_SCHEMA_CLASS": "drf_spectacular.openapi.AutoSchema",
    "EXCEPTION_HANDLER": "myapp.exceptions.jsend_exception_handler",
}

SPECTACULAR_SETTINGS = {
    "TITLE": "User Service API",
    "VERSION": "1.2.0",
    "DESCRIPTION": """
### 서비스 소개
사용자 계정 및 프로필을 관리하는 API.

### 인증 방식
- 모든 API는 JWT 인증 필요 (`bearerAuth`)
""",
    "OAS_VERSION": "3.1.0",      # OpenAPI 3.1 출력
    "COMPONENT_SPLIT_REQUEST": True,
}
```

**자동 문서 엔드포인트** — `urls.py`
```python
from drf_spectacular.views import SpectacularAPIView, SpectacularSwaggerView

urlpatterns = [
    path("api/schema/", SpectacularAPIView.as_view(), name="schema"),
    path("api/docs/", SpectacularSwaggerView.as_view(url_name="schema"), name="swagger"),
]
```

## 1. info 블록 표현 방법

`SPECTACULAR_SETTINGS`의 `TITLE`, `VERSION`, `DESCRIPTION`으로 작성 (§0 참고). description은 Markdown 텍스트.

## 2. server / 라우팅 표현 방법

`urls.py`에서 path prefix를 잡는다. path converter는 `<str:id>`/`<str:orderId>`처럼 camelCase 이름을 유지.

```python
# urls.py
from django.urls import path, include
from rest_framework.routers import DefaultRouter
from .views import UserViewSet, OrderViewSet

router = DefaultRouter()
router.register(r"users", UserViewSet, basename="users")

urlpatterns = [
    path("commerce/user-service-admin/api/v1/", include(router.urls)),
    path(
        "commerce/user-service-admin/api/v1/users/<str:id>/orders/<str:orderId>/",
        OrderViewSet.as_view({"get": "retrieve"}),
    ),
]
```

> DRF `DefaultRouter`는 기본 URL을 plural snake_case가 아닌 ViewSet `basename`을 따른다. **`basename="users"`로 복수형 명시.**

## 3. Operation 메타데이터 표현 방법

| SKILL.md 규칙 | drf-spectacular 표현 |
|---|---|
| tags | `@extend_schema(tags=["users"])` |
| summary | `@extend_schema(summary="사용자 정보 조회")` |
| operationId | `@extend_schema(operation_id="getUserById")` — 반드시 명시 |
| description | `@extend_schema(description="...")` |
| parameters | `@extend_schema(parameters=[OpenApiParameter(name="id", description="...", location=OpenApiParameter.PATH, type=str)])` |
| requestBody Content-Type | DRF 기본 `application/json` |
| responses | `@extend_schema(responses={200: ApiResponseSerializer, 404: OpenApiResponse(...)})` |

### 좋은 예 / 나쁜 예

```python
# O 좋은 예
from drf_spectacular.utils import extend_schema, OpenApiParameter, OpenApiResponse
from rest_framework.viewsets import ViewSet
from rest_framework.response import Response

class UserViewSet(ViewSet):
    serializer_class = UserResponseSerializer

    @extend_schema(
        operation_id="getUserById",
        summary="사용자 정보 조회",
        description="id로 단일 사용자를 조회한다. 탈퇴한 사용자는 404를 반환한다.",
        tags=["users"],
        parameters=[
            OpenApiParameter(
                name="id",
                description="조회할 사용자의 ID",
                location=OpenApiParameter.PATH,
                type=str,
                required=True,
            ),
        ],
        responses={
            200: UserResponseSerializer,
            404: OpenApiResponse(description="Not Found"),
        },
    )
    def retrieve(self, request, id=None):
        user = user_service.find_by_id(id)
        return jsend_ok(UserResponseSerializer(user).data)
```

```python
# X 나쁜 예
class UserViewSet(ViewSet):
    def retrieve(self, request, id=None):      # @extend_schema 없음 → 자동 생성 빈약
        return Response(user_service.find_by_id(id))   # JSend wrapping 없음
```

## 4. securitySchemes 표현 방법

DRF Authentication 클래스에 대응되는 `OpenApiAuthenticationExtension`을 만들거나, `SPECTACULAR_SETTINGS`의 `APPEND_COMPONENTS`로 직접 등록.

```python
# settings.py
SPECTACULAR_SETTINGS = {
    # ... (§0 설정)
    "APPEND_COMPONENTS": {
        "securitySchemes": {
            "bearerAuth": {
                "type": "http",
                "scheme": "bearer",
                "bearerFormat": "JWT",
                "description": (
                    "JWT 기반 인증. `Authorization: Bearer {token}` 헤더로 전달. "
                    "토큰은 `/auth/login`에서 발급."
                ),
            }
        }
    },
    "SECURITY": [{"bearerAuth": []}],   # 전역 기본 보안
}

# 인증 불필요 엔드포인트 — @extend_schema로 비활성화
class HealthView(APIView):
    @extend_schema(auth=[])   # 빈 배열로 보안 비활성화
    def get(self, request): return Response("OK")
```

## 5. DTO/스키마 표현 방법

DRF에서는 **`Serializer`** 가 DTO 역할을 한다. drf-spectacular은 Serializer를 OpenAPI 스키마로 자동 변환한다.

- 요청/응답 분리: **`CreateUserRequestSerializer`** 와 **`UserResponseSerializer`** 를 분리.
- 필드 메타데이터: `help_text`(=description), `extend_schema_field`로 `examples`/`format` 보강.
- nullable은 `allow_null=True` 사용. drf-spectacular은 OpenAPI 3.1 `type: ["string","null"]`로 변환.

```python
# O 요청/응답 분리, 메타데이터 완비
from rest_framework import serializers
from drf_spectacular.utils import extend_schema_serializer, OpenApiExample

@extend_schema_serializer(examples=[
    OpenApiExample("성공 케이스", value={"email": "user@example.com", "name": "홍길동"}),
])
class CreateUserRequestSerializer(serializers.Serializer):
    """사용자 생성 요청"""
    email = serializers.EmailField(help_text="사용자 이메일")
    name = serializers.CharField(help_text="표시 이름")

class UserResponseSerializer(serializers.Serializer):
    """사용자 응답"""
    id = serializers.UUIDField(help_text="사용자 ID")
    email = serializers.EmailField(help_text="사용자 이메일")
    deleted_at = serializers.DateTimeField(
        help_text="탈퇴 일시 (탈퇴 안 한 경우 null)",
        allow_null=True,
        required=False,
    )
```

```python
# X 자동 이름, 요청 응답 겸용, help_text 없음
class UserSerializer(serializers.ModelSerializer):
    class Meta:
        model = User
        fields = "__all__"            # 자동 생성 → 메타데이터 빈약
        # CreateUser와 Response 겸용
```

## 6. JSend 응답 바디 구현 방법

**JSend wrapper** — Serializer + 헬퍼:

```python
# myapp/jsend.py
from rest_framework import serializers
from rest_framework.response import Response

class ApiResponseSerializer(serializers.Serializer):
    data = serializers.JSONField(allow_null=True)
    code = serializers.IntegerField()
    message = serializers.CharField(allow_null=True)

def jsend_ok(data, status=200, message="OK"):
    return Response({"data": data, "code": status, "message": message}, status=status)

def jsend_error(code: int, message: str, data=None):
    # 4xx/5xx에서 data는 optional — 검증 오류 상세 등 추가 정보가 필요할 때 인자로 전달
    body = {"code": code, "message": message}
    if data is not None:
        body["data"] = data
    return Response(body, status=code)
```

**ViewSet 사용**: §3 좋은 예 참고.

**204 No Content (Delete)** — `Response(status=204)`:
```python
@extend_schema(operation_id="deleteUser", responses={204: None})
def destroy(self, request, id=None):
    user_service.delete(id)
    return Response(status=204)
```

**공통 에러 응답** — 커스텀 EXCEPTION_HANDLER:
```python
# myapp/exceptions.py
from rest_framework.views import exception_handler
from rest_framework.response import Response

def jsend_exception_handler(exc, context):
    response = exception_handler(exc, context)
    if response is None:
        return Response({"code": 500, "message": "Internal Server Error"}, status=500)
    return Response({"code": response.status_code, "message": str(exc)},
                    status=response.status_code)
```
settings.py의 `REST_FRAMEWORK["EXCEPTION_HANDLER"]`에 위 경로를 지정(§0 참고).

## 7. Django (DRF) 고유 PR 체크리스트

SKILL.md §7 공통 체크리스트에 **추가**로 다음을 확인한다.

- [ ] 모든 ViewSet/APIView의 액션에 `@extend_schema(operation_id=...)`가 명시되어 있는가? (자동 생성값 금지)
- [ ] Serializer가 요청/응답 분리되어 있고 `fields = "__all__"`을 남용하지 않았는가?
- [ ] 각 Serializer 필드에 `help_text`(description)가 있는가?
- [ ] nullable이 `allow_null=True`로 표현되었고 별도 `nullable: true`를 직접 명시하지 않았는가?
- [ ] `EXCEPTION_HANDLER`가 settings에 등록되어 있고 4xx/5xx가 JSend 포맷으로 반환되는가?
- [ ] `SPECTACULAR_SETTINGS["OAS_VERSION"] = "3.1.0"`이 설정되어 있는가?
- [ ] 라우터 `basename`이 복수형 + kebab-case 리소스명을 따르는가?
- [ ] ViewSet vs APIView 사용이 일관되고(혼용 시 이유가 명확), 응답 wrapping이 일관되는가?
