# FN-02 Google 로그인 구현 및 검증

## 구현 범위
- `POST /api/auth/google` 요청 `{ "idToken": "<Google ID 토큰>" }` (상태 200)
- Google JWKS로 ID 토큰 서명, 만료, 발급자(`iss`), 대상(`aud`), 인증된 이메일(`email_verified`) 검증
- 첫 Google 로그인 시 `users.google_subject`에 Google `sub` 저장 및 기본 프로필 생성
- 기존 Google 회원은 `sub`를 기준으로 조회 후 로그인, Access/Refresh Token 발급
- 기존 이메일·비밀번호 회원과 동일 이메일일 경우 **자동 연결하지 않음**. 명시적 계정 연결 기능은 별도 기획 필요

## 로컬 설정
FN-01의 JWT 비밀값 및 MySQL 설정이 필요하며, FN-02의 Google ID 토큰 대상
OAuth 웹 클라이언트 ID를 `application-secret.yml`의 `moadok.auth.google-client-id`에 설정합니다.
(이 파일이 `application.yml`보다 우선하므로, 값이 없을 때만 `MOADOK_JWT_SECRET`·`MOADOK_GOOGLE_CLIENT_ID` 환경 변수를 사용)

```powershell
$env:MOADOK_GOOGLE_CLIENT_ID = "<실제 FE1과 합의한 웹 OAuth 클라이언트 ID>"
.\gradlew.bat test --console=plain
.\gradlew.bat bootRun
```

> client ID는 일반적으로 비밀키가 아니지만, 서버 비밀키와 Google client secret은 Git에 넣지 않습니다.
> Android 쪽에서 전달하는 값은 **Google access token이 아니라 ID token**입니다.
> `aud`가 서버 설정의 클라이언트 ID와 일치해야 합니다.

## 호출 예시

```http
POST /api/auth/google
Content-Type: application/json

{"idToken":"<Android Google 로그인에서 발급한 ID 토큰>"}
```

성공 응답은 FN-01과 동일한 `AuthResponse`입니다.

```json
{
  "userId": 21,
  "email": "user@gmail.com",
  "accessToken": "<서버 JWT>",
  "refreshToken": "<서버 Refresh Token>",
  "tokenType": "Bearer",
  "expiresIn": 900,
  "newUser": true
}
```

- `newUser=true`: 가입 절차 화면(SCR-02)으로 이동
- `newUser=false`: 구독 홈(SCR-03)으로 이동
- Google 선택 취소: FE1에서 로그인 화면 유지
- 검증 실패: 서버에서 HTTP 401 `LOGIN_FAILED` 처리, FE1에서 안내 메시지 표시

## 테스트
1. `compileJava` 및 `test` 통과 (FN-01 포함 회귀 테스트)
2. Google ID 토큰 검증 단위 테스트: 정상/발급자 불일치/audience 불일치/미인증 이메일/만료/서명 실패
3. 신규 계정: 실제 Google 로그인 → 회원 생성, `google_subject`, 프로필 생성 확인
4. 같은 Google 계정 재로그인 → 동일 userId, `newUser=false` 확인
5. 다른 Client ID 토큰 및 변조된 토큰 → 401 확인
6. 기존 이메일 계정과 같은 이메일 → 자동 연결 거부 확인 (정책 결정 필요)
7. FE1 앱 로그인 취소/오류 표시 및 신규·기존 화면 이동 확인

**중요:** 단위 테스트는 외부 Google 서버 호출을 수행하지 않습니다. 실제 Google 로그인은
FE1의 정상 ID 토큰과 프로젝트 OAuth 클라이언트 ID가 준비된 후 별도 검증해야 합니다.

## 병합 정책
이 패치는 FN-01 브랜치 **위에서** 추가한 변경만 담습니다.
FN-01을 `develop`에 먼저 병합한 뒤 FN-02 PR을 생성하는 방식이 권장됩니다.
