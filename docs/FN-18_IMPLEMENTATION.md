# FN-18 — 파티원 납부 상태 체크 (BE1)

## 기능명세서 v0.4 범위

- 파티 호스트만 파티원별 납부 완료·미납을 변경합니다 (D-01 호스트 단독 기록).
- 멤버 역할 파티에서는 납부 상태를 노출하지 않으며 변경·이력 API도 403으로 차단합니다.
- 변경 시점의 상태, 변경 전후 값, 사유(`MANUAL` 또는 `RESET`), 시각을 DB에 저장합니다.
- 구독의 `nextPaymentDate`가 다음 주기로 변경되면 현재 주기의 납부 상태는 전원 미납으로 초기화합니다.
- 파티 조회 결과는 `unpaidCount`로 "N명 미납" 배지 구현에 활용할 수 있습니다.

## 구현 설계

- `GET /api/parties`, `GET /api/parties/{partyId}`는 **DB를 변경하지 않습니다.** 주기 차이가 있으면 응답에서 즉시 전원 미납으로 표시합니다.
- 5분 간격 스케줄러가 납부 상태를 실제 DB에 초기화하고 `RESET` 이력을 저장합니다.
- `PATCH` 요청 시 해당 파티의 주기를 먼저 동기화하므로, 스케줄러 실행 전 상태 변경도 올바르게 처리됩니다.
- **주기 전환 감지는 연결 구독의 `nextPaymentDate`가 갱신되는 것에 의존합니다.** 구독 결제일을 자동으로 진전시키는 BE2 기능(FN-10)과 통합 검증이 필요합니다. 이 패치만으로 구독의 `nextPaymentDate`가 갱신되지는 않습니다.
- 동일한 납부 상태로 다시 변경해도 중복 `MANUAL` 이력을 기록하지 않습니다.
- 파티 삭제 시 연결된 납부 이력도 정리합니다.
- FN-16의 파티 수정은 기존 정책대로 파티원 목록을 교체하므로, **파티 수정 시 현재 납부 상태가 초기화됩니다.** 이전 이력은 조회 가능하게 유지됩니다.

## API

모든 요청에는 `Authorization: Bearer <accessToken>` 헤더가 필요합니다.

| Method | Path | 정상 상태 | 설명 |
|---|---|---|---|
| PATCH | `/api/parties/{partyId}/members/{memberId}` | 200 | 호스트가 납부 상태 변경 |
| GET | `/api/parties/{partyId}/history` | 200 | 호스트가 변경 이력 조회 |
| GET | `/api/parties/{partyId}` | 200 | 납부 상태, 미납 인원 조회 (읽기 전용) |

### 상태 변경 요청

```json
{"paid": true}
```

### 응답의 추가 필드 예시

```json
{
  "unpaidCount": 1,
  "periodAnchor": "2026-11-30",
  "members": [
    {"id": 101, "name": "철수", "paid": true},
    {"id": 102, "name": "영희", "paid": false}
  ]
}
```

`PartyResponse`에는 FN-16에서 반환하던 `id`, `subscriptionId`, `serviceName`, `role`, `totalAmount`, `participantCount`, `perPersonAmount`, `receivableAmount`, `payableAmount`, `createdAt`, `updatedAt`도 그대로 포함됩니다.

멤버 역할 파티에서는 `paid: null`, `unpaidCount: null`입니다. 프런트엔드는 "납부 상태는 호스트가 관리해요" 안내를 표시해야 합니다.

### 이력 응답 예시

```json
[
  {
    "id": 55,
    "memberId": 101,
    "memberName": "철수",
    "previousPaid": false,
    "paid": true,
    "reason": "MANUAL",
    "changedAt": "2026-11-23T11:30:00"
  }
]
```

### 오류

- 유효하지 않은 `paid`(null) 또는 형식: 400
- 토큰 없음/무효: 401
- 다른 사람 파티/없는 파티/없는 멤버: 404
- `MEMBER` 역할 파티의 납부 변경·이력: 403

## 통합 테스트

```powershell
.\gradlew.bat compileJava --console=plain
.\gradlew.bat test --console=plain
.\gradlew.bat bootRun --console=plain
```

FN-16으로 생성한 HOST 파티와 실제 저장된 `members[].id`를 사용해 테스트합니다.

```powershell
# $base, $headers, $party는 FN-16 API 테스트에서 설정한 변수
$memberId = $party.members[0].id
$body = @{paid=$true} | ConvertTo-Json
Invoke-RestMethod -Method PATCH -Uri "$base/api/parties/$($party.id)/members/$memberId" -Headers $headers -ContentType 'application/json' -Body $body
Invoke-RestMethod -Method GET -Uri "$base/api/parties/$($party.id)/history" -Headers $headers
```

### 추가 권한 테스트

- 다른 계정이 호스트 파티의 `PATCH`/이력 조회: 404
- MEMBER 역할 파티의 `PATCH`/이력 조회: 403
- 같은 상태 2회 `PATCH`: 이력 1회만 기록
- 다음 주기로 `nextPaymentDate` 변경: 조회에서 미납 표시, 스케줄러 실행 후 DB 초기화 + `RESET` 이력

## BE2 연동 및 주의사항

- 새 엔티티 `party_payment_history`는 로컬 `spring.jpa.hibernate.ddl-auto=update` 환경에서 생성될 수 있지만 실제 배포 환경에는 DB 마이그레이션 계획이 필요합니다.
- 스케줄러는 전체 파티를 순회하므로 서비스 규모가 커지면 배치 처리·동시 실행 방지 및 대량 조회 최적화가 필요합니다.
- `CurrentUser.id()`와 구독 소유권 검사는 유지합니다. `TEMP_USER_ID=1L`로 되돌리지 마세요.
- FN-16과 FN-18이 같은 파티 코드를 수정하므로 현재 통합 브랜치에서 단계별로 테스트하고 PR을 준비합니다.
