# 모아독 Server

> Gmail 연동 자동 등록과 파티 정산을 지원하는 스마트 구독 지출 관리 앱 「모아독」의 백엔드 API 서버

## 프로젝트 소개

모아독 Android 앱이 사용하는 REST API 서버입니다. 사용자·구독·파티 데이터를 저장하고 통계를 제공합니다.

> Gmail 메일 조회와 파싱은 **앱(기기) 내부에서** 처리합니다. 서버는 메일 원문을 받거나 저장하지 않고, 추출된 구독 정보만 저장합니다.

### 주요 기능 (담당 BE 기능)

| 영역 | 내용 | 관련 기능 |
| --- | --- | --- |
| 회원 | 이메일·Google 가입/로그인, 토큰 발급·재발급, 로그아웃, 회원 탈퇴 | FN-01~03, 21 |
| 구독 | 등록·조회·수정·삭제, 자동 등록 결과 일괄 저장, 최근 결제 내역 기록 | FN-07~10 |
| 통계 | 월 총지출, 전월 대비 증감률, 카테고리 비율 | FN-12 |
| 해지 | 서비스별 해지 페이지 URL 제공 | FN-15 |
| 파티 | 파티 생성·수정·삭제, 파티원 납부 상태 저장 (호스트 단독 기록) | FN-16, 18 |
| 파일 | 프로필 사진·서비스 아이콘 이미지 업로드 | FN-20, 23 |

### 기술 스택

| 구분 | 내용 |
| --- | --- |
| 프레임워크 | Spring Boot |
| 데이터베이스 | MySQL |
| 빌드 | Gradle |

<!-- TODO: 프로젝트 생성 후 언어(Kotlin/Java), Spring Boot·JDK 버전, 주요 의존성(JPA, Security 등)을 채워주세요 -->

### 관련 저장소·문서

- 클라이언트: `moadok-android` (Kotlin + Jetpack Compose)
- 기능명세서 `모아독_기능명세서_v0_4.xlsx`, 유스케이스·화면명세서 `모아독_유스케이스_기능_화면명세서_v0_3.docx`

## 실행 방법

> 서버 프로젝트 생성 전 기준의 안내입니다. 프로젝트 세팅(1주차) 후 실제 설정에 맞게 갱신해주세요.

### 요구 사항

- JDK 17 이상
- MySQL 8.x

### 1. 데이터베이스 생성

```sql
CREATE DATABASE moadok DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

### 2. 비밀 설정 파일 작성

`src/main/resources/application-secret.yml`을 만들고 DB 접속 정보 등 비밀 값을 넣습니다.
이 파일과 `.env`는 **git에 올리지 않습니다.** 실제 값은 팀 내부 채널로 공유합니다.

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/moadok
    username: <DB 사용자>
    password: <DB 비밀번호>
```

`application.yml`에서 다음과 같이 불러옵니다.

```yaml
spring:
  config:
    import: optional:classpath:application-secret.yml
```

### 3. 실행

```bash
./gradlew bootRun     # Windows: gradlew.bat bootRun
./gradlew test        # 테스트
```

## 브랜치 규칙 요약

| 브랜치 | 용도 |
| --- | --- |
| `main` | 배포·제출용. 직접 push 금지 |
| `develop` | 개발 통합 브랜치. 모든 PR의 대상 |
| `feature/FN-xx-설명` | 기능 개발. `develop`에서 분기 (예: `feature/FN-16-party-api`) |

- 커밋: `feat` / `fix` / `docs` / `refactor` / `chore` 접두어 사용
- PR은 `develop`으로, **같은 파트(BE) 1명 승인** 후 머지

자세한 규칙은 [CONTRIBUTING.md](CONTRIBUTING.md)를 참고하세요.
