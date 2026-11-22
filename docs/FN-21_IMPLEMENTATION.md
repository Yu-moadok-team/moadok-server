# FN-21 회원 탈퇴 API

## 요청

- `DELETE /api/users/me`
- 인증: `Authorization: Bearer <Access Token>`
- 성공 응답: `204 No Content`
- 인증 누락/탈퇴 후 기존 JWT 사용: `401 Unauthorized`
- 다른 회원에 영향 없이 **현재 로그인 회원만** 삭제합니다.

## 서버 측 정리 범위

1. 본인 파티의 납부 변경 이력, 파티원, 파티
2. 본인 구독의 결제 내역 및 구독
3. 본인 프로필, 연결된 프로필 이미지(다른 프로필에서 참조하지 않으면 DB 커밋 후 삭제)
4. Refresh Token 세션과 회원 계정

트랜잭션 도중 오류가 나면 DB 삭제는 롤백됩니다. 디스크 파일 삭제는 DB 커밋 후 시도합니다.
이미지만 업로드하고 프로필로 지정하지 않은 파일, 다른 외부 시스템의 기록은 별도 정리 정책이 필요합니다.

## FE 협업 사항

- 탈퇴 전 확인 팝업: `모든 구독 정보가 삭제되며 되돌릴 수 없어요`
- 성공 시: `탈퇴가 완료됐어요` 표시 후 SCR-01 이동
- Android에서 Google/Gmail 권한 철회 (서버는 Google OAuth refresh token을 보관하지 않음)
- 로컬 토큰, 구독 캐시, 알림 데이터 삭제
- Google 재로그인은 새 계정으로 처리 (서버 회원 기록이 삭제됐으므로)

## 검증

1. 로컬 MySQL에는 **탈퇴 전용 테스트 계정**만 사용합니다. 공유/실사용 계정 탈퇴 테스트 금지.
2. 이메일 회원가입 -> 본인 구독/파티/결제 이력/프로필 생성
3. `DELETE /api/users/me` -> HTTP 204
4. `users`, `user_profiles`, `auth_refresh_sessions`, `subscriptions`, `subscription_payments`, `parties`, `party_members`, `party_payment_history`에 해당 회원의 데이터가 없는지 확인
5. 같은 JWT로 `GET /api/users/me` -> HTTP 401
6. 다른 테스트 계정의 데이터는 그대로 유지되는지 확인
7. 다시 같은 이메일로 회원가입하면 신규 회원으로 처리되는지 확인

**주의:** 서비스에서 `TEMP_USER_ID`가 남아 있으면 회원별 삭제 검증이 성립하지 않습니다.
