# FN-03 JWT 인증·토큰 재발급·로그아웃

## 구현 범위

- `POST /api/auth/refresh` (익명 접근 허용): 저장된 Refresh Token을 검증하고 이전 토큰을 폐기한 뒤 새 Access / Refresh Token 반환
- `POST /api/auth/logout` (Bearer JWT 필요): 해당 계정의 토큰 버전을 증가시켜 이전 Access Token 거부, 해당 회원 Refresh Session 전체 삭제 (204)
- JWT는 HMAC-SHA256 서명, 만료시간, issuer, `kind=access`, `ver=회원 tokenVersion` 및 회원 존재 여부를 검증
- 정적 공개 자원과 인증 진입점 이외의 요청에 JWT 인증 필요
- 인증된 회원 ID는 `CurrentUser.id()`에서 서버 검증 JWT subject로만 추출

## 전제 조건과 경고

- FN-01 회원·JWT 발급 기반이 **이미 포함된 브랜치**에서만 적용합니다.
- FN-02 Google 로그인과 코드는 분리했습니다. 추후 FN-02를 병합할 때 충돌이 발생하면 인증 설정을 함께 조정해야 합니다.
- **매우 중요:** BE2의 기존 구독/통계 API에 남아 있는 `userId=1` 사용이나 소유권 검증 미비는 이 PR만으로 해결되지 않습니다.
  JWT 인증이 성공하더라도 타 사용자 데이터가 노출될 수 있으니 BE2와 회원별 데이터 격리 검증을 완료하기 전에는 배포하지 마세요.
- 로그아웃은 해당 계정의 모든 Access/Refresh 세션을 무효화합니다. 기기별 로그아웃 정책은 추후 협의 사항입니다.
- 실제 토큰 값이나 JWT 비밀값(`application-secret.yml`의 `jwt-secret`)은 Git/PR/로그에 올리지 않습니다.
- FN-01이 `develop`에 병합되기 전에는 FN-03 PR을 `develop`에 올리면 FN-01 변경이 함께 표시됩니다.

## 테스트 요청

`POST /api/auth/refresh`:

```json
{"refreshToken":"<login response refreshToken>"}
```

정상 응답(200)은 `AuthResponse`, 이전 Refresh Token 재사용은 401을 기대합니다.

`POST /api/auth/logout`:

- 헤더: `Authorization: Bearer <login accessToken>`
- 본문 없음
- 정상 응답: `204 No Content`
- 로그아웃 후 이전 Access Token으로 보호된 API 접근 시 401
- 로그아웃 후 이전 Refresh Token 재사용 시 401

## 로컬 실행

1. `application-secret.yml`에 JWT 비밀값 입력 및 MySQL 준비
2. `./gradlew.bat compileJava --console=plain`
3. `./gradlew.bat test --console=plain`
4. `./gradlew.bat bootRun`
5. 회원가입/로그인, 재발급 회전, 재사용 거부, 로그아웃 이전 토큰 거부, FN-01 회귀 테스트 수행

## 검증 범위

이 패치는 파일 수준에서 FN-01 기준 차이를 검증했습니다. 실제 사용자 PC에서의 Gradle/MySQL/HTTP 통합 동작은 별도로 확인해야 합니다.
