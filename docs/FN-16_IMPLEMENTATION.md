# FN-16 파티 생성·수정·삭제 (BE1)

## 범위

기능명세서 v0.4 / FN-16 / D-01, D-06, D-15 기준.

- 본인 인증(JWT) 후 자신의 구독을 선택하여 파티 생성
- 파티 목록·상세 조회, 수정, 삭제
- 총 요금 생략 시 연결 구독 금액 자동 사용; 직접 수정 가능
- `HOST`/`MEMBER`, 본인 포함 인원 2~6명
- 호스트의 멤버 이름은 인원-1개, 멤버의 호스트 이름은 1개
- 금액 표시를 위해 FN-17의 1인당 요금/받을 금액/보낼 금액 계산을 포함
- 다른 계정의 구독을 연결하거나 파티를 조회·수정·삭제하지 못하게 제한

**FN-18의 납부 상태 변경, 주기 초기화, 변경 이력 API는 이번 PR에서 제외했습니다.**
`Party.periodAnchor`, `PartyMember.paid`는 이전 로컬 테스트 DB와의 스키마 호환 및 FN-18 확장을 위해 테이블에 유지하지만, FN-16에서는 납부 데이터를 변경하지 않습니다.

## API

모든 요청은 `Authorization: Bearer <accessToken>` 필요.

| Method | Path | 정상 상태 |
| --- | --- | --- |
| POST | `/api/parties` | 201 Created |
| GET | `/api/parties` | 200 OK |
| GET | `/api/parties/{partyId}` | 200 OK |
| PUT | `/api/parties/{partyId}` | 200 OK |
| DELETE | `/api/parties/{partyId}` | 204 No Content |

### 생성/수정 요청

```json
{
  "subscriptionId": 12,
  "role": "HOST",
  "totalAmount": null,
  "participantCount": 3,
  "members": ["철수", "영희"]
}
```

- `totalAmount`가 null이면 선택한 구독의 `amount` 사용. 최종 총 요금은 1원 이상.
- `role`은 `HOST` 또는 `MEMBER`.
- `participantCount`는 2~6, 본인 포함.
- `HOST`: `members.length == participantCount - 1`.
- `MEMBER`: `members.length == 1` (호스트 이름만).
- 이름은 앞뒤 공백을 제거하며 1~20자.
- 로그인한 회원이 소유한 구독만 연결 가능.

### 응답 예시

```json
{
  "id": 1,
  "subscriptionId": 12,
  "serviceName": "Netflix",
  "role": "HOST",
  "totalAmount": 17000,
  "participantCount": 3,
  "perPersonAmount": 5667,
  "receivableAmount": 11334,
  "payableAmount": 0,
  "members": [
    {"id": 1, "name": "철수"},
    {"id": 2, "name": "영희"}
  ],
  "createdAt": "2026-11-23T10:00:00",
  "updatedAt": "2026-11-23T10:00:00"
}
```

예시 ID·시간은 실제 DB 상황에 따라 달라집니다.

### 오류 처리

- 유효하지 않은 인원·이름·금액: 400 (`INVALID_INPUT`)
- 토큰 없음·무효 토큰: 401
- 존재하지 않거나 자기 소유가 아닌 구독·파티: 404 (`NOT_FOUND`, 리소스 존재 여부 노출 방지)

## 로컬 검증

```powershell
.\gradlew.bat compileJava --console=plain
.\gradlew.bat test --console=plain
.\gradlew.bat bootRun
```

파티 생성 전에 현재 계정 소유의 구독을 등록해야 합니다. **현재 기반 FN-03 브랜치의 기존 BE2 `SubscriptionService`에는 `TEMP_USER_ID = 1L`이 남아 있을 수 있습니다.** 이 경우 일반 테스트 회원의 구독과 파티 소유자 ID가 달라, 파티 API가 404를 반환하는 것이 정상적인 소유권 차단입니다. FN-16 검증 전에 BE2와 협의하여 구독 API의 사용자 식별을 `CurrentUser.id()`로 전환해야 합니다. 기존 임시 사용자 ID 때문에 소유권 검증을 완화하지 마세요.

테스트 시 반드시 정상 생성·수정·삭제와 함께 다른 회원의 구독·파티 접근 차단도 검증하세요.

## 의존성 및 PR

- 기반: `feature/FN-03-jwt-session` (FN-01 + FN-03 코드 포함)
- 새 브랜치: `feature/FN-16-party-crud`
- FN-01, FN-03이 `develop`에 병합된 후 FN-16 PR을 `develop` 대상으로 정리
- 원본 BE1 백업의 FN-18 API와 납부 이력 로직은 의도적으로 제외
