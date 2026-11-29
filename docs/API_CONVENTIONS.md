# API 공통 규칙

모아독 앱(FE, Kotlin)과 서버(BE, Java)가 함께 지키는 REST API 규칙입니다.
개별 API를 만들거나 연동할 때 이 문서를 기준으로 하고, 규칙을 바꿔야 하면 FE·BE가 합의한 뒤 이 문서를 먼저 고칩니다.

> 이 문서는 **공통 규칙**입니다. API별 상세 명세는 springdoc(Swagger)으로 자동 생성할 예정입니다. ([7. API 문서](#7-api-문서-swagger))

## 목차

1. [URL 형식](#1-url-형식)
2. [HTTP 메서드](#2-http-메서드)
3. [JSON 데이터 규칙](#3-json-데이터-규칙)
4. [필수·null 규칙](#4-필수null-규칙)
5. [에러 응답과 상태 코드](#5-에러-응답과-상태-코드)
6. [인증](#6-인증)
7. [API 문서 (Swagger)](#7-api-문서-swagger)
8. [예시 1: 구독 수동 등록 (FN-08)](#8-예시-1-구독-수동-등록-fn-08)
9. [예시 2: 파싱 결과 일괄 저장 (FN-07)](#9-예시-2-파싱-결과-일괄-저장-fn-07)
10. [특이사항](#10-특이사항)

---

## 1. URL 형식

- 모든 API는 **`/api`로 시작**하고, 리소스는 **복수 명사**로 씁니다.
- 여러 단어는 **소문자 kebab-case**: `/api/cancel-urls` (O) / `/api/cancelUrls` (X)
- 개별 리소스는 경로에 ID: `/api/subscriptions/{subscriptionId}`
- 하위 리소스는 중첩: `/api/parties/{partyId}/members/{memberId}`
- URL에 동사를 넣지 않습니다. 동작은 HTTP 메서드로 표현합니다. `POST /api/subscriptions` (O) / `POST /api/subscriptions/create` (X)
- 필터·정렬은 쿼리 파라미터(camelCase): `GET /api/subscriptions?status=ACTIVE`
- 끝에 `/`를 붙이지 않습니다.

**예외 (명시적으로 허용)**

| 경로 | 이유 |
| --- | --- |
| `/api/auth/...` (예: `/api/auth/login`, `/api/auth/google`, `/api/auth/refresh`) | 인증은 리소스가 아니라 동작 |
| `/api/subscriptions/batch` | 여러 건을 한 번에 저장하는 일괄 처리 (FN-07) |
| `/api/users/me` | 로그인한 본인 정보 |

리소스 예시 (확정 아님, 실제 경로는 Swagger 기준)

| 리소스 | 경로 | 관련 기능 |
| --- | --- | --- |
| 구독 | `/api/subscriptions` | FN-07~10 |
| 결제 내역 | `/api/subscriptions/{subscriptionId}/payments` | FN-10 |
| 통계 | `/api/statistics/monthly?yearMonth=2026-11` | FN-12 |
| 해지 URL | `/api/cancel-urls` | FN-15 |
| 파티 | `/api/parties`, `/api/parties/{partyId}/members` | FN-16, 18 |
| 이미지 | `/api/images` | FN-20, 23 |

## 2. HTTP 메서드

| 메서드 | 용도 | 성공 상태 코드 | 응답 본문 |
| --- | --- | --- | --- |
| `GET` | 조회 | 200 OK | 조회한 리소스(목록은 배열) |
| `POST` | 생성 | 201 Created | 생성된 리소스 (서버가 만든 `id` 포함) |
| `PUT` | 전체 수정 (폼 전체를 다시 보냄. 예: SCR-07 수정 모드) | 200 OK | 수정된 리소스 |
| `PATCH` | 일부 수정 (상태 하나만 바꿈. 예: 해지됨 처리, 납부 상태 변경) | 200 OK | 수정된 리소스 |
| `DELETE` | 삭제 | 204 No Content | 없음 |

- `GET`은 데이터를 바꾸지 않습니다.
- `PUT`에서 보내지 않은 선택 필드는 `null`로 저장됩니다(=지워짐). 일부만 바꾸려면 `PATCH`를 씁니다.
- 로그인(`POST /api/auth/login`)처럼 생성이 아닌 `POST`는 200 OK를 반환합니다.

## 3. JSON 데이터 규칙

### 3-1. 필드 이름

- **camelCase**: `serviceName`, `nextPaymentDate` (O) / `service_name`, `ServiceName` (X)
- 불리언은 `is`/`has` 접두어를 쓰지 않고 형용사·과거분사로: `read`, `paid`, `enabled`
  (Java의 `isXxx` getter와 Jackson 직렬화 이름이 어긋나는 문제를 피하기 위함)
- 날짜는 `~Date`, 일시는 `~At`으로 끝냅니다: `startDate`, `canceledDate`, `createdAt`

### 3-2. 날짜·시간 (ISO-8601)

| 종류 | 형식 | 예시 | Java 타입 | Kotlin 타입 |
| --- | --- | --- | --- | --- |
| 날짜 | `yyyy-MM-dd` | `"2026-11-18"` | `LocalDate` | `String` → `LocalDate.parse()` (또는 어댑터) |
| 일시 | `yyyy-MM-ddTHH:mm:ss` | `"2026-11-15T09:00:00"` | `LocalDateTime` | `String` → `LocalDateTime.parse()` (또는 어댑터) |
| 연월 | `yyyy-MM` | `"2026-11"` | `YearMonth` | `String` |

- 모든 날짜·시간은 **한국 시간(Asia/Seoul) 기준**이며 타임존 오프셋(`+09:00`, `Z`)을 붙이지 않습니다.
- 숫자 타임스탬프(`1763164800000`)나 배열(`[2026,11,18]`)로 보내지 않습니다.
- 밀리초는 보내지 않습니다(초 단위까지).

### 3-3. 금액

- 금액은 **정수(원 단위)** 입니다. 소수·문자열·콤마 금지: `17000` (O) / `17000.0`, `"17,000"`, `"₩17,000"` (X)
- 타입: Java `Long`/`long`, Kotlin `Long`
- 화면 표시용 포맷(`₩17,000`)은 앱에서 처리합니다.
- 나눗셈이 필요한 계산(파티 1인당 금액 등)은 **원 단위 반올림** 후 정수로 보냅니다(FN-17).
- `currency` 필드는 `"KRW"`(기본)와 `"USD"` 등 외화를 사용합니다. 외화 구독의 `amount`는 **해당 통화의 정수 금액**(예: $22 → `22`)이며, 구독·결제 내역 API는 원래 통화 그대로 주고받습니다.
- **월 통계(`/api/statistics/monthly`)만** 모든 금액을 원화로 환산해서 응답합니다. 환산 기준은 [10-1. 통계 외화 환산](#10-1-통계-외화-환산-fn-12)을 참고하세요.

### 3-4. 열거형(enum)

- 값은 **대문자 SNAKE_CASE 문자열**로 주고받고, 화면에 보이는 한국어 이름은 앱이 변환합니다.
- 앱은 모르는 값이 와도 죽지 않도록 기본값(예: `ETC`)으로 처리합니다.

| 필드 | 값 | 화면 표시 |
| --- | --- | --- |
| `billingCycle` | `MONTHLY` / `YEARLY` / `WEEKLY` | 월간 / 연간 / 주간 |
| `category` | `VIDEO` / `MUSIC` / `AI` / `GAME` / `WORK` / `NEWS` / `ETC` | 영상 / 음악 / AI / 게임 / 업무 / 뉴스 / 기타 |
| `status` (구독) | `ACTIVE` / `CANCELED` | 구독 중 / 해지됨 |
| `source` (구독) | `MANUAL` / `GMAIL` | 수동 등록 / 자동 등록 |
| `role` (파티) | `HOST` / `MEMBER` | 호스트 / 멤버 |

## 4. 필수·null 규칙

앱은 Kotlin이라 null 처리가 엄격해서, 필수라고 생각한 필드에 `null`이 오면 바로 파싱 에러(앱 크래시)가 납니다.
서버는 Java라 값을 안 채우면 쉽게 `null`이 섞입니다. 그래서 **모든 요청·응답 필드에 "필수 / null 가능"을 명시**합니다.

### 4-1. 표기 방법

API 명세(이 문서의 예시, Swagger 설명)의 필드 표에는 반드시 아래 두 열을 둡니다.

| 열 | 의미 |
| --- | --- |
| **필수** | `O`: 항상 값이 있음(요청이면 반드시 보내야 함) / `X`: 선택 |
| **null 가능** | `O`: `null`이 올 수 있음 / `X`: 절대 `null` 아님 |

### 4-2. 공통 규칙

1. **응답에서 필드를 빼지 않습니다.** 값이 없으면 키를 생략하지 말고 `"memo": null`처럼 `null`로 보냅니다.
   (서버는 Jackson의 `NON_NULL` 설정을 쓰지 않습니다.)
2. **목록(배열)은 절대 `null`이 아닙니다.** 비어 있으면 `[]`를 보냅니다.
3. **불리언·숫자(개수, 금액)는 `null`을 쓰지 않습니다.** 기본값(`false`, `0`)을 보냅니다. 단, "값이 없음"이 의미가 있는 경우(예: 전월 데이터가 없어 증감률을 숨겨야 할 때)는 null 가능으로 명시합니다.
4. 빈 문자열 `""`과 `null`을 섞어 쓰지 않습니다. 선택 문자열 값이 없으면 `null`입니다. (서버는 요청의 `""`를 `null`로 바꿔 저장)
5. 요청에서 선택 필드는 보내지 않거나 `null`로 보내면 됩니다. 서버가 기본값이 있는 필드(예: `category` → `ETC`)는 명세에 기본값을 적습니다.

### 4-3. 코드에서 지키는 방법

- **BE (Java)**: 응답 DTO는 `record` 또는 Lombok `@Getter` 클래스로 만들고, 필수 필드는 생성 시점에 반드시 채웁니다. 요청 DTO는 `@NotNull`, `@NotBlank`, `@Size`, `@Positive` 등 Bean Validation으로 검증합니다.
- **FE (Kotlin)**: 응답 data class에서 "null 가능 O" 필드만 `String?`처럼 nullable로 선언합니다. 명세에서 null 가능 X인 필드를 임의로 nullable로 바꾸지 말고, 실제로 null이 오면 BE에 알려 서버를 고칩니다.

```kotlin
// FE 예시: 명세의 null 가능 여부와 1:1로 맞춘다
data class SubscriptionResponse(
    val id: Long,                 // 필수, null X
    val serviceName: String,      // 필수, null X
    val paymentMethod: String?,   // 선택, null O
    val memo: String?,            // 선택, null O
)
```

## 5. 에러 응답과 상태 코드

### 5-1. 공통 에러 응답 형식

성공 응답은 리소스를 그대로 보내고(감싸지 않음), **에러일 때만** 아래 형식으로 보냅니다.

```json
{
  "status": 400,
  "code": "INVALID_INPUT",
  "message": "입력값을 확인해 주세요",
  "errors": [
    { "field": "amount", "reason": "금액은 1 이상이어야 해요" }
  ],
  "timestamp": "2026-11-15T09:00:00"
}
```

| 필드 | 타입 | 필수 | null 가능 | 설명 |
| --- | --- | --- | --- | --- |
| `status` | number | O | X | HTTP 상태 코드와 같은 값 |
| `code` | string | O | X | 에러 코드(아래 표). **앱은 이 값으로 분기** |
| `message` | string | O | X | 개발자용 한국어 설명(로그·디버깅용). 화면 문구는 앱이 명세 문구를 사용 |
| `errors` | array | O | X | 필드별 검증 오류. 없으면 `[]` |
| `errors[].field` | string | O | X | 오류가 난 필드 이름. 배열 안 항목은 `subscriptions[1].amount` 형식 |
| `errors[].reason` | string | O | X | 오류 이유 |
| `timestamp` | string(일시) | O | X | 에러 발생 시각 |

### 5-2. 주요 상태 코드

| 코드 | 의미 | 언제 | 앱 처리 |
| --- | --- | --- | --- |
| **200** OK | 성공 | 조회·수정·로그인 성공 | — |
| **201** Created | 생성 성공 | `POST`로 리소스 생성 | — |
| 204 No Content | 성공(본문 없음) | `DELETE` 성공 | — |
| **400** Bad Request | 잘못된 요청 | 필수값 누락, 형식·범위 오류, 날짜 규칙 위반 | `errors`의 `field`로 해당 칸에 오류 표시 |
| **401** Unauthorized | 인증 실패 | 토큰 없음·만료·위조, 로그인 실패 | 토큰 재발급 시도 → 실패 시 SCR-01로 이동 (FN-03) |
| **403** Forbidden | 권한 없음 | 다른 사용자의 구독·파티에 접근, 멤버가 납부 상태 변경 시도 | 오류 안내 |
| **404** Not Found | 없음 | 존재하지 않거나 삭제된 리소스 | 예: "삭제된 구독이에요" (FN-22) |
| 409 Conflict | 충돌 | 이미 가입된 이메일 등 중복 | 예: "이미 가입된 이메일이에요" (FN-01) |
| **500** Internal Server Error | 서버 오류 | 예상하지 못한 서버 오류 | "잠시 후 다시 시도해 주세요" 등 공통 안내 |

### 5-3. 에러 코드

| `code` | 상태 | 설명 |
| --- | --- | --- |
| `INVALID_INPUT` | 400 | 요청 값 검증 실패 (`errors`에 상세) |
| `UNAUTHORIZED` | 401 | 토큰 없음·위조 |
| `TOKEN_EXPIRED` | 401 | 액세스 토큰 만료 → 재발급 요청 |
| `LOGIN_FAILED` | 401 | 이메일 또는 비밀번호 불일치 |
| `FORBIDDEN` | 403 | 접근 권한 없음 |
| `NOT_FOUND` | 404 | 리소스 없음 |
| `DUPLICATE_EMAIL` | 409 | 이미 가입된 이메일 |
| `INTERNAL_ERROR` | 500 | 서버 내부 오류 (상세 내용은 서버 로그에만 남기고 응답에 스택 트레이스를 넣지 않음) |

새 에러 코드가 필요하면 이 표에 먼저 추가합니다.

## 6. 인증

- 로그인·회원가입 성공 시 서버가 JWT(액세스 토큰)를 발급합니다(FN-01~03).
- 인증이 필요한 모든 요청은 헤더에 토큰을 넣습니다.

```
Authorization: Bearer <JWT>
```

- `Bearer`와 토큰 사이에 공백 한 칸. 토큰은 앱의 암호화 저장소에만 보관하고 로그에 출력하지 않습니다.
- 인증 없이 호출하는 API: 회원가입, 로그인, Google 로그인, 토큰 재발급 (`/api/auth/**`)
- 사용자 식별은 토큰으로 합니다. 요청 본문이나 URL에 `userId`를 넣지 않습니다(다른 사람 데이터 접근 방지).
- 토큰 만료 시간·재발급 방식은 BE1이 정해 이 문서에 추가합니다.

## 7. API 문서 (Swagger)

- 개별 API 명세는 **springdoc-openapi(Swagger)로 코드에서 자동 생성**할 예정입니다. (Spring Boot 4.x 호환 버전 사용)
- 도입 후 로컬에서 <http://localhost:8080/swagger-ui/index.html> 로 확인합니다. (에뮬레이터: `http://10.0.2.2:8080/swagger-ui/index.html`)
- BE는 컨트롤러·DTO에 설명(`@Operation`, `@Schema`)을 달고, 특히 **필드의 필수·null 가능 여부**를 `@Schema(requiredMode = ..., nullable = ...)`로 표시합니다.
- 이 문서의 규칙과 Swagger가 다르면 이 문서를 기준으로 맞춥니다.

---

## 8. 예시 1: 구독 수동 등록 (FN-08)

SCR-07(구독 추가) 화면에서 입력한 값을 저장합니다. 담당: FE1 · BE2 / 목표: 2주차

```
POST /api/subscriptions
Authorization: Bearer <JWT>
Content-Type: application/json
```

### 요청

```json
{
  "serviceName": "Netflix",
  "iconUrl": null,
  "currency": "KRW",
  "amount": 17000,
  "billingCycle": "MONTHLY",
  "nextPaymentDate": "2026-11-18",
  "paymentMethod": "체크카드",
  "startDate": "2025-03-18",
  "category": "VIDEO",
  "memo": null
}
```

| 필드 | 타입 | 필수 | null 가능 | 규칙 (기능 상세 FN-08) |
| --- | --- | --- | --- | --- |
| `serviceName` | string | O | X | 1~30자, 공백만 입력 불가 |
| `iconUrl` | string | X | O | 업로드·검색한 아이콘 이미지 URL(FN-23). 없으면 `null` → 앱이 내장 아이콘 또는 이니셜 표시 |
| `currency` | string | X | O | 기본 `"KRW"` (`null`이면 `KRW`로 저장) |
| `amount` | number(정수) | O | X | 원 단위 정수, 1 이상 |
| `billingCycle` | enum | O | X | `MONTHLY` / `YEARLY` / `WEEKLY` (화면 기본값 월간) |
| `nextPaymentDate` | string(날짜) | O | X | 오늘 또는 이후 날짜만 |
| `paymentMethod` | string | X | O | 최대 30자 (D-11) |
| `startDate` | string(날짜) | X | O | 오늘 또는 이전 날짜만 (D-11) |
| `category` | enum | X | O | `null`이면 `ETC`로 저장 |
| `memo` | string | X | O | 최대 100자 |

### 응답 — 201 Created

```json
{
  "id": 12,
  "serviceName": "Netflix",
  "iconUrl": null,
  "currency": "KRW",
  "amount": 17000,
  "billingCycle": "MONTHLY",
  "nextPaymentDate": "2026-11-18",
  "paymentMethod": "체크카드",
  "startDate": "2025-03-18",
  "category": "VIDEO",
  "memo": null,
  "status": "ACTIVE",
  "canceledDate": null,
  "source": "MANUAL",
  "createdAt": "2026-11-15T14:30:00"
}
```

| 필드 | 타입 | 필수 | null 가능 | 설명 |
| --- | --- | --- | --- | --- |
| `id` | number | O | X | 구독 ID. 앱은 이 값으로 알림을 예약(FN-13)하고 알림 내역에 저장(FN-22) |
| `serviceName` | string | O | X | |
| `iconUrl` | string | O | O | 없으면 `null` |
| `currency` | string | O | X | |
| `amount` | number(정수) | O | X | 원 단위 |
| `billingCycle` | enum | O | X | |
| `nextPaymentDate` | string(날짜) | O | X | |
| `paymentMethod` | string | O | O | 입력하지 않았으면 `null` (화면에는 "-") |
| `startDate` | string(날짜) | O | O | 입력하지 않았으면 `null` (화면에는 "-") |
| `category` | enum | O | X | 미선택 시 `ETC` |
| `memo` | string | O | O | |
| `status` | enum | O | X | 등록 직후 항상 `ACTIVE` |
| `canceledDate` | string(날짜) | O | O | 해지됨 처리한 날짜(FN-09). `ACTIVE`이면 `null` |
| `source` | enum | O | X | 수동 등록은 `MANUAL` |
| `createdAt` | string(일시) | O | X | |

> 응답의 **필수 = O**는 "키가 항상 존재한다"는 뜻입니다. 값이 없을 수 있는 필드는 null 가능 O로 표시합니다.

### 에러 응답 예시 — 400 Bad Request

```json
{
  "status": 400,
  "code": "INVALID_INPUT",
  "message": "입력값을 확인해 주세요",
  "errors": [
    { "field": "serviceName", "reason": "필수 항목이에요" },
    { "field": "nextPaymentDate", "reason": "다음 결제일은 오늘 이후여야 해요" }
  ],
  "timestamp": "2026-11-15T14:30:00"
}
```

---

## 9. 예시 2: 파싱 결과 일괄 저장 (FN-07)

앱(FE2)이 Gmail 결제 메일을 기기 안에서 파싱(FN-05·06)하고, SCR-10(자동 등록 결과 확인)에서 사용자가 확인·수정·선택한 항목을 **한 번에** 저장합니다. 담당: FE2 · BE2 / 목표: BE 3주차, FE 4주차

```
POST /api/subscriptions/batch
Authorization: Bearer <JWT>
Content-Type: application/json
```

> 🔒 **메일 원문, 메일 제목, 발신자 주소, Gmail 메시지 ID 등 메일 관련 정보는 보내지 않습니다.**
> 서버에는 사용자가 확인한 구독 정보(서비스명·금액·결제일·주기 등)만 저장합니다.

### 요청

```json
{
  "subscriptions": [
    {
      "serviceName": "Netflix",
      "iconUrl": null,
      "currency": "KRW",
      "amount": 17000,
      "billingCycle": "MONTHLY",
      "nextPaymentDate": "2026-11-18",
      "category": "VIDEO"
    },
    {
      "serviceName": "YouTube Premium",
      "iconUrl": null,
      "currency": "KRW",
      "amount": 14900,
      "billingCycle": "MONTHLY",
      "nextPaymentDate": "2026-11-25",
      "category": "VIDEO"
    }
  ]
}
```

| 필드 | 타입 | 필수 | null 가능 | 규칙 |
| --- | --- | --- | --- | --- |
| `subscriptions` | array | O | X | SCR-10에서 **선택한 항목만**. 1개 이상 (0개면 앱에서 등록 버튼 비활성) |
| `subscriptions[].serviceName` | string | O | X | 1~30자 |
| `subscriptions[].iconUrl` | string | X | O | 지원 서비스는 앱 내장 아이콘을 쓰므로 보통 `null` |
| `subscriptions[].currency` | string | X | O | 기본 `"KRW"` |
| `subscriptions[].amount` | number(정수) | O | X | 원 단위 정수, 1 이상. "확인 필요" 항목은 사용자가 값을 채운 뒤에만 보냄 |
| `subscriptions[].billingCycle` | enum | O | X | `MONTHLY` / `YEARLY` / `WEEKLY` |
| `subscriptions[].nextPaymentDate` | string(날짜) | O | X | 오늘 또는 이후 날짜 |
| `subscriptions[].category` | enum | X | O | 지원 서비스는 앱이 카테고리를 채워 보냄. `null`이면 `ETC` |

- 결제 수단·시작일·메모는 자동 등록 단계에서 받지 않습니다. 필요하면 등록 후 구독 수정(FN-09)으로 입력합니다.
- 서버는 이 API로 저장한 구독의 `source`를 `GMAIL`로 기록합니다.
- **전부 저장하거나 전부 저장하지 않습니다(트랜잭션).** 한 항목이라도 검증에 실패하면 아무것도 저장하지 않고 400을 반환합니다.
- "이미 등록됨" 항목(같은 서비스가 이미 등록된 경우)은 앱이 선택할 수 없게 막고 요청에 넣지 않습니다(FN-07). 앱은 기존 구독 목록(`GET /api/subscriptions`)과 서비스명을 비교해 판단합니다.

### 응답 — 201 Created

```json
{
  "savedCount": 2,
  "subscriptions": [
    {
      "id": 13,
      "serviceName": "Netflix",
      "iconUrl": null,
      "currency": "KRW",
      "amount": 17000,
      "billingCycle": "MONTHLY",
      "nextPaymentDate": "2026-11-18",
      "paymentMethod": null,
      "startDate": null,
      "category": "VIDEO",
      "memo": null,
      "status": "ACTIVE",
      "canceledDate": null,
      "source": "GMAIL",
      "createdAt": "2026-11-15T14:35:00"
    },
    {
      "id": 14,
      "serviceName": "YouTube Premium",
      "iconUrl": null,
      "currency": "KRW",
      "amount": 14900,
      "billingCycle": "MONTHLY",
      "nextPaymentDate": "2026-11-25",
      "paymentMethod": null,
      "startDate": null,
      "category": "VIDEO",
      "memo": null,
      "status": "ACTIVE",
      "canceledDate": null,
      "source": "GMAIL",
      "createdAt": "2026-11-15T14:35:00"
    }
  ]
}
```

| 필드 | 타입 | 필수 | null 가능 | 설명 |
| --- | --- | --- | --- | --- |
| `savedCount` | number | O | X | 저장한 구독 수. 앱의 "구독 N개를 등록했어요" 문구에 사용 |
| `subscriptions` | array | O | X | 저장된 구독 목록(요청 순서와 같음). 각 항목은 [예시 1의 응답](#응답--201-created)과 같은 구조 |

앱은 응답의 각 `id`로 결제 알림을 예약합니다(FN-13).

### 에러 응답 예시 — 400 Bad Request

두 번째 항목의 금액이 비어 있는 경우 (아무것도 저장되지 않음)

```json
{
  "status": 400,
  "code": "INVALID_INPUT",
  "message": "입력값을 확인해 주세요",
  "errors": [
    { "field": "subscriptions[1].amount", "reason": "필수 항목이에요" }
  ],
  "timestamp": "2026-11-15T14:35:00"
}
```

---

## 10. 특이사항

### 10-1. 통계 외화 환산 (FN-12)

`GET /api/statistics/monthly`는 외화 결제를 **결제일 환율로 원화 환산**해서 합산합니다. 구독·결제 내역 API의 금액은 원래 통화 그대로입니다.

| 항목 | 내용 |
| --- | --- |
| 환율 출처 | [Frankfurter](https://frankfurter.dev) — 유럽중앙은행(ECB) 기준 환율. 무료, API 키 불필요 |
| 호출 주소 | `https://api.frankfurter.dev/v1/{yyyy-MM-dd}?base={통화}&symbols=KRW` (설정 `moadok.exchange.base-url`로 변경 가능) |
| 지난 결제일 | 그날 환율. 주말·공휴일은 직전 영업일 환율(API가 자동 처리). `exchange_rates` 테이블에 캐시하고 다시 조회하지 않음 |
| 오늘 이후 결제 예정 | 아직 그날 환율이 없으므로 **최신 환율** 사용 (서버 메모리 캐시 1시간). 결제일이 지나면 그날 환율로 바뀜 |
| 환율 API 장애 | 마지막으로 저장된 환율로 대체. 그것도 없으면 합계에서 제외하고 `unconvertedCount`로 건수 표시 |
| 반올림 | `외화 금액 × 환율`을 원 단위 반올림 |
| 주의 | 실제 카드 청구액(카드사 환율·해외결제 수수료)과 차이가 있는 **참고용 금액**입니다. 앱은 `converted=true`이면 "결제일 환율로 환산한 금액이에요 (참고용)"을 표시합니다 |

**응답 필드 (기존 필드 + 추가 필드)**

| 필드 | 설명 |
| --- | --- |
| `currency` | 항상 `"KRW"`. 이 필드가 없으면 환산 이전 버전 서버 (앱은 이때 서버 통계를 쓰지 않고 기기에서 계산) |
| `totalAmount`, `previousAmount` | 이번 달·지난달 총지출 (원화) |
| `converted` | 외화 결제를 환산한 금액이 포함되면 `true` |
| `unconvertedCount` | 환율을 구하지 못해 합계에서 빠진 결제 건수 (정상: `0`) |
| `subscriptions[]` | 이번 달 결제가 있는 구독별 내역: `subscriptionId`, `currency`, `paymentCount`, `amount`(원래 통화 합계), `krwAmount`(원화 합계). `krwAmount` 합 = `totalAmount`. 앱이 파티 받을/보낼 금액을 같은 환율로 환산해 순수 지출(FN-19)을 계산할 때 사용 |

---

## 변경 이력

| 날짜 | 변경 내용 |
| --- | --- |
| 2026-10-07 | 최초 작성 (공통 규칙, FN-07·FN-08 예시) |
| 2026-11-30 | 외화 `currency`·`amount` 규칙 정리, 10. 특이사항(통계 외화 환산·환율 출처) 추가 |
