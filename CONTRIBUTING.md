# 기여 가이드 (moadok-server)

모아독 팀의 협업 규칙입니다. 이 저장소는 **백엔드(BE) 파트** 저장소입니다.

## 1. 브랜치 전략

```
main ← develop ← feature/FN-xx-설명
```

| 브랜치 | 설명 | 규칙 |
| --- | --- | --- |
| `main` | 배포·제출용 안정 버전 | 직접 push 금지. `develop`이 안정화되면 PM이 머지 |
| `develop` | 개발 통합 브랜치 | 직접 push 금지. 모든 기능 PR의 대상 |
| `feature/FN-xx-설명` | 기능 개발 브랜치 | `develop`에서 분기, 작업 후 `develop`으로 PR |

### 브랜치 이름

- 형식: `feature/FN-xx-설명`
- `FN-xx`는 기능명세서의 기능 ID, 설명은 **영문 소문자 + 하이픈(kebab-case)** 으로 짧게 씁니다.
- 예시: `feature/FN-01-email-auth`, `feature/FN-16-party-api`

### 작업 흐름

```bash
# 1. 최신 develop에서 브랜치 생성
git checkout develop
git pull origin develop
git checkout -b feature/FN-08-manual-subscription

# 2. 작업 후 커밋
git add .
git commit -m "feat: 구독 수동 등록 폼 추가 (FN-08)"

# 3. 원격에 올리고 develop으로 PR 생성
git push origin feature/FN-08-manual-subscription
```

- PR 전에 `develop`의 최신 변경을 반영(`git pull origin develop` 또는 rebase)하고 충돌을 해결합니다.
- 머지된 feature 브랜치는 삭제합니다.

## 2. 커밋 메시지

### 형식

```
<type>: <설명> (FN-xx)
```

- 설명은 한글로, 무엇을 했는지 간결하게 씁니다. 마침표는 붙이지 않습니다.
- 관련 기능이 있으면 끝에 `(FN-xx)`를 붙입니다.

### type

| type | 용도 | 예시 |
| --- | --- | --- |
| `feat` | 새 기능 | `feat: 구독 등록·조회 API 구현` |
| `fix` | 버그 수정 | `fix: 전월 대비 증감률 계산 오류 수정 (FN-12)` |
| `docs` | 문서 수정 | `docs: README 실행 방법 보완` |
| `refactor` | 동작 변화 없는 코드 개선 | `refactor: 구독 서비스 계층 예외 처리 공통화` |
| `chore` | 빌드·설정·의존성 등 기타 | `chore: MySQL 드라이버 의존성 추가` |

## 3. Pull Request

- **대상 브랜치는 항상 `develop`** 입니다. (`main`으로 직접 PR 금지)
- PR 템플릿의 항목(관련 FN 번호, 작업 내용, 스크린샷, `closes #이슈번호`)을 채웁니다.
- 제목은 커밋 메시지 형식을 따릅니다. 예) `feat: 구독 등록·조회 API 구현 (FN-xx)`
- **같은 파트(BE) 팀원 1명 이상 승인** 후 머지합니다. 본인 PR은 본인이 머지하되, 승인 없이 머지하지 않습니다.
- PR 하나에는 기능 하나(FN 하나)를 담는 것을 원칙으로 합니다.
- 리뷰 코멘트는 반영하거나 답글로 이유를 남긴 뒤 해결 처리합니다.

## 4. 이슈

- 작업 시작 전 이슈를 만들고 담당자를 지정합니다.
- 템플릿: **기능 요청**(FN 단위 작업), **버그 리포트**
- PR 본문에 `closes #이슈번호`를 적으면 머지 시 이슈가 자동으로 닫힙니다.

## 5. 기타

- 키·비밀번호·토큰 등 비밀 값은 절대 커밋하지 않습니다. (`application-secret.yml`, `.env` 사용, git 제외 대상)
- 명세와 다르게 구현해야 하면 PM에게 먼저 공유하고, 기능명세서 「변경 이력」에 기록합니다.
