# FN-01 이메일 회원가입·로그인 (독립 PR)

## 구현 범위

- `POST /api/auth/signup`: 이메일·비밀번호·확인·이름 검증 후 회원과 기본 프로필 생성. 성공 시 HTTP 201
- `POST /api/auth/login`: 이메일/비밀번호 검증 후 토큰 발급. 성공 시 HTTP 200
- 비밀번호는 BCrypt로 해싱, 이메일 소문자 정규화, 중복은 409, 로그인 실패는 401
- 응답: `userId`, `email`, `accessToken`, `refreshToken`, `tokenType`, `expiresIn`, `newUser`
- 발급 공통 기반: JWT(15분)와 해시 저장 refresh token(30일). **재발급/로그아웃 API 자체는 FN-03에서 추가**
- `ProfileService.initialize`는 FN-01의 가입 시 이름 저장을 위한 최소 구현
- Google 로그인 및 계정 탈퇴 코드 제외 (FN-02, FN-21)

## 중요한 범위 제약

- 이번 PR은 `/api/auth/**`에만 Spring Security 필터 체인을 적용합니다.
  기존 구독·통계·프로필 API의 인가·소유권 검증은 아직 통합되지 않았으므로, 실제 사용자에게 공개하지 마세요.
- **FN-03**에서 모든 개인 API에 JWT 검증을 적용하고, **BE2 코드의 임시 userId=1을 실제 로그인 사용자 ID로 변경**해야 합니다.
- JWT 비밀값(`moadok.auth.jwt-secret`)은 32바이트 이상이어야 하며 `application-secret.yml`에 넣습니다. 이 파일이 `application.yml`보다 우선하므로, 값이 있으면 `MOADOK_JWT_SECRET` 환경 변수는 쓰이지 않습니다. 로그·Git에 값을 노출하지 마세요.
- `application-secret.yml`과 `.env`는 포함하지 않습니다.
- `AuthService`에서 비밀번호 확인·이메일 중복을 처리하지만, 실제 동시 가입 경쟁에서 DB 고유키 충돌은 통합 검증이 필요합니다.
- FN-02에서는 `UserAccount`에 Google 계정 식별 필드를 확장해야 합니다.

## 요청/응답 예시

`POST /api/auth/signup` (201):

```json
{"email":"test@example.com","password":"Abcd1234!","passwordConfirm":"Abcd1234!","name":"테스트"}
```

`POST /api/auth/login` (200):

```json
{"email":"test@example.com","password":"Abcd1234!"}
```

성공 예시(토큰은 예시용 문자열):

```json
{
  "userId": 1,
  "email": "test@example.com",
  "accessToken": "<signed JWT>",
  "refreshToken": "<random token>",
  "tokenType": "Bearer",
  "expiresIn": 900,
  "newUser": true
}
```

## 로컬 검증

1. `git status --short`로 깨끗한 FN-01 브랜치인지 확인
2. 패치를 `git apply --check` 후 `git apply`로 적용
3. 기존 로컬 `application-secret.yml` MySQL 설정을 그대로 사용
4. `application-secret.yml`의 `moadok.auth.jwt-secret`에 32바이트 이상 값 입력 (파일에 값이 없을 때만 `MOADOK_JWT_SECRET` 환경 변수 사용)
5. `./gradlew.bat compileJava` 및 `./gradlew.bat test`
6. `./gradlew.bat bootRun` 후 회원가입 201, 로그인 200, 중복 가입 409, 잘못된 비밀번호 401, 필드 오류 400 테스트
7. 변경 파일 목록이 FN-01 전용인지 확인 후 커밋·Push·PR 작성

## 미검증

- 이 아카이브는 사용자 PC의 Gradle/MySQL/Android 환경에서 아직 실행 검증하지 않았습니다.
- 이번 코드의 브랜치 분리 및 정적 비교는 `origin/develop` 커밋 `6538b1e`을 기준으로 수행했습니다.
