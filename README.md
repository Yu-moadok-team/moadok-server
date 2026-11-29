# 모아독 Server

> Gmail 연동 자동 등록과 파티 정산을 지원하는 스마트 구독 지출 관리 앱 「모아독」의 백엔드 API 서버

## 프로젝트 소개

모아독은 여러 서비스·결제 수단에 흩어진 구독을 한곳에 모아 결제일과 총지출을 한눈에 보여주는 Android 앱입니다.
Gmail 결제 메일 자동 등록, 결제 전 알림, 해지 페이지 바로가기, 공유 계정(파티) 정산을 반영한 순수 지출 계산을 제공합니다.
이 저장소는 앱이 사용하는 REST API 서버로, 회원·구독·파티 데이터를 저장하고 통계와 해지 URL을 제공합니다.

> **Gmail 연동·결제 메일 조회·파싱(FN-04~06)은 앱(FE2)이 Gmail API를 직접 호출해 기기 안에서 처리합니다.**
> 서버는 메일 원문을 받거나 저장하지 않고, 앱이 보낸 **파싱 결과(구독 정보)만** 받아 저장합니다(FN-07).

### 서버 담당 기능

| 영역 | 내용 | 관련 기능 | 담당 |
| --- | --- | --- | --- |
| 회원 | 이메일·Google 가입/로그인, 토큰 발급·재발급, 로그아웃 | FN-01~03 | BE1 |
| 구독 | 수동 등록·조회·수정·삭제, 자동 등록 결과 일괄 저장, 결제 내역 기록 | FN-07~10 | BE2 |
| 통계 | 월 총지출, 전월 대비 증감률, 카테고리 비율 | FN-12 | BE2 |
| 해지 | 서비스별 해지 페이지 URL 제공 | FN-15 | BE1 |
| 파티 | 파티 생성·수정·삭제, 파티원 납부 상태 저장 (호스트 단독 기록) | FN-16, 18 | BE1 |
| 마이페이지 | 프로필 수정, 회원 탈퇴 | FN-20, 21 | BE1 |
| 파일 | 이미지 업로드 (프로필 사진·서비스 아이콘 공통) | FN-20, 23 | BE2 |

## 팀 구성

| 역할 | 인원 | 주요 담당 |
| --- | --- | --- |
| PM | 1 | 일정·명세 관리, 결정 사항 정리, 결제 메일 샘플 수집 |
| FE1 (Android) | 1 | 회원가입·로그인, 구독 등록·목록·상세, 캘린더·통계, 해지 이동, 마이페이지 |
| FE2 (Android) | 1 | Gmail 연동·메일 조회·파싱, 자동 등록 결과 확인, 알림, 파티 정산 |
| BE1 (Server) | 1 | 회원·인증, 해지 URL, 파티, 프로필·회원 탈퇴 API |
| BE2 (Server) | 1 | 구독 CRUD·일괄 저장, 통계, 결제 내역, 이미지 업로드 API |

기간: 6주 (2026년 10월 ~ 11월). 기능별 담당과 목표 주차는 기능명세서 「기능 목록」 탭을 기준으로 합니다.

## 기술 스택

| 구분 | 내용 |
| --- | --- |
| 언어 | Java 21 |
| 프레임워크 | Spring Boot, Spring Data JPA |
| 데이터베이스 | MySQL 9.7 LTS |
| 기타 | Bean Validation, Lombok, springdoc-openapi(Swagger, 도입 예정) |
| 빌드 | Gradle (Groovy DSL) |
| 클라이언트 | [Yu-moadok-team/moadok-android](https://github.com/Yu-moadok-team/moadok-android) (Kotlin, Jetpack Compose) |

## 개발 환경

아래 값은 `build.gradle`, `gradle/wrapper/gradle-wrapper.properties`, `src/main/resources/application.yml` 기준입니다.

| 항목 | 버전·값 |
| --- | --- |
| Java | **21** (Gradle toolchain `languageVersion = 21`). **Eclipse Temurin 21** 권장 |
| Spring Boot | **4.1.1** |
| Spring Dependency Management 플러그인 | 1.1.7 |
| Gradle (Wrapper) | 9.7.1 |
| MySQL | **9.7 LTS**, 포트 **3306**, DB 이름 `moadok` |
| 서버 포트 | 8080 (기본값) |
| 패키지 | `com.moadok.server` (메인 클래스 `ServerApplication`) |

### 주요 의존성 (`build.gradle`)

버전은 Spring Boot 4.1.1이 관리합니다(버전을 따로 적지 않음).

| 의존성 | 용도 |
| --- | --- |
| `spring-boot-starter-webmvc` | REST API (Spring MVC, 내장 Tomcat 8080) |
| `spring-boot-starter-data-jpa` | Spring Data JPA (Hibernate) |
| `spring-boot-starter-validation` | 요청 값 검증 (`@NotNull`, `@Size` 등) |
| `mysql-connector-j` (runtimeOnly) | MySQL JDBC 드라이버 |
| `lombok` (compileOnly + annotationProcessor) | getter·생성자 등 보일러플레이트 생성 |
| `spring-boot-starter-*-test` (webmvc·data-jpa·validation) | 테스트 |

> JPA 설정이 `ddl-auto: update`라서, DB(`moadok`)만 만들어 두면 테이블은 엔티티 기준으로 서버 실행 시 자동 생성·갱신됩니다.

## 로컬 실행 방법 (Windows PowerShell)

### 1. Java 21 설치

```powershell
winget install EclipseAdoptium.Temurin.21.JDK
```

설치 후 **터미널을 닫았다가 다시 열고** 확인합니다.

```powershell
java -version    # openjdk version "21.x.x" ... Temurin 이 나오면 정상
```

### 2. MySQL 9.7 LTS 설치

1. MySQL 공식 사이트에서 **MySQL 9.7 LTS Windows MSI 설치 파일**을 받아 설치합니다.
2. 설치 마지막의 **MySQL Configurator**에서
   - 포트: **3306** (기본값 유지)
   - **root 비밀번호**를 설정하고 잊지 않게 기록해 둡니다. (저장소·채팅방에 올리지 마세요)
   - Windows 서비스로 등록(기본값) 후 완료합니다.

### 3. DB 생성

시작 메뉴의 **MySQL Command Line Client**(또는 PATH에 등록된 경우 `mysql -u root -p`)로 접속해 실행합니다.

```sql
CREATE DATABASE moadok;
```

### 4. 비밀 설정 파일 만들기

예시 파일을 복사해 `application-secret.yml`을 만들고 **본인 DB 계정**(username, password)을 입력합니다.

```powershell
Copy-Item src\main\resources\application-secret.yml.example src\main\resources\application-secret.yml
```

```yaml
spring:
  datasource:
    username: root            # 본인 DB 사용자
    password: <본인 비밀번호>

moadok:
  auth:
    jwt-secret: <32바이트 이상 임의 문자열>     # FN-01 JWT 서명용
    google-client-id: <웹 OAuth 클라이언트 ID>  # FN-02 Google 로그인
```

- `application-secret.yml`과 `.env`는 **git에 올라가지 않습니다**(.gitignore). 예시 파일(`.example`)에는 실제 값을 넣지 마세요.
- DB 주소(`jdbc:mysql://localhost:3306/moadok`)는 `application.yml`에 있고, `application.yml`이 `optional:classpath:application-secret.yml`을 불러옵니다.
- **불러온 `application-secret.yml`이 `application.yml`보다 우선**합니다. 그래서 `jwt-secret`을 이 파일에 넣으면 `MOADOK_JWT_SECRET` 환경 변수는 쓰이지 않습니다(이 파일에 값이 없을 때만 환경 변수 사용).

### 5. IntelliJ에서 실행

1. IntelliJ IDEA에서 `moadok-server` 폴더를 엽니다(*Open* → 폴더 선택, Gradle 프로젝트로 인식).
2. **Lombok annotation processing 켜기**: *Settings → Build, Execution, Deployment → Compiler → Annotation Processors* → **Enable annotation processing** 체크
   (프로젝트를 열 때 오른쪽 아래에 Enable 알림이 뜨면 눌러도 됩니다)
3. **Gradle JVM을 21로 설정**: *Settings → Build, Execution, Deployment → Build Tools → Gradle* → **Gradle JVM: 21 (Temurin)**
4. `src/main/java/com/moadok/server/ServerApplication.java`를 열고 `main` 옆 ▶ 버튼으로 실행합니다.

명령줄로 실행할 수도 있습니다.

```powershell
.\gradlew.bat bootRun
```

### 6. 실행 확인

> 아래 확인은 **MySQL이 설치·실행 중인 PC** 기준입니다. Spring Data JPA가 서버 시작 시 DB에 접속하므로, MySQL이 꺼져 있으면 서버가 뜨지 않습니다([자주 나는 에러](#자주-나는-에러) 참고).
> MySQL 없이 **빌드만 확인할 땐 `.\gradlew.bat assemble`** 을 사용합니다. (`bootRun`·`build`는 DB 접속이 필요)

- 콘솔 로그에 **`Started ServerApplication`** 이 나오면 서버가 뜬 것입니다.
- 브라우저에서 <http://localhost:8080> 에 접속했을 때 **Whitelabel Error Page**가 나오면 정상입니다. (아직 `/` 경로에 API가 없어서 나오는 화면)
- Android 에뮬레이터에서는 `http://10.0.2.2:8080`으로 이 서버에 접속합니다.

## 자주 나는 에러

| 에러 메시지 | 원인·해결 |
| --- | --- |
| `Cannot find a Java installation on your machine matching ... {languageVersion=21 ...}` | Java 21이 설치되지 않았습니다. [1번](#1-java-21-설치)의 설치 명령을 실행하고, IntelliJ의 **Gradle JVM을 21**로 설정합니다. |
| `Access denied for user 'root'@'localhost'` | DB 계정·비밀번호가 틀렸습니다. `src/main/resources/application-secret.yml`의 username/password를 확인합니다. (파일 이름·위치, 들여쓰기도 확인) |
| `Access denied for user ''@'localhost' (using password: NO)` | `application-secret.yml`이 없거나 값이 비어 있습니다. [4번](#4-비밀-설정-파일-만들기)대로 `.example`을 복사해 만들었는지, 파일 이름에 `.example`이 남아 있지 않은지 확인합니다. |
| `Communications link failure` (로그 끝에 `Unable to determine Dialect without JDBC metadata`, `Application run failed`가 함께 나옴) | MySQL이 설치되지 않았거나 꺼져 있습니다. JPA가 서버 시작 시 DB에 접속하기 때문에 MySQL이 꺼져 있으면 서버 실행(`bootRun`, IntelliJ ▶)이 실패합니다. `Win + R` → `services.msc` → **MySQL97** 등 이름이 `MySQL`로 시작하는 서비스(설치 시 지정한 이름)가 *실행 중*인지 확인하고, 아니면 *시작*합니다. 마지막 줄의 Dialect 에러는 DB에 접속하지 못해서 따라 나오는 메시지입니다. |
| `Public Key Retrieval is not allowed` | MySQL 재시작 직후 등에 나올 수 있는 MySQL 인증 관련 에러입니다. 나오면 BE에 알려 주세요. (`application.yml`의 DB URL에 `allowPublicKeyRetrieval=true` 옵션을 추가해 해결) |
| `.\gradlew.bat build` 가 테스트에서 실패 | `build`는 테스트(`ServerApplicationTests`)까지 실행하는데, 테스트가 DB에 접속하므로 MySQL이 없으면 실패합니다. **빌드만 확인할 땐 `.\gradlew.bat assemble`** 을 사용합니다. |
| 커밋 시 `LF will be replaced by CRLF` 경고 | 줄바꿈 변환 안내일 뿐이라 **무시해도 됩니다.** (`.gitattributes`로 관리) |

## API 문서

- **API 공통 규칙**: [docs/API_CONVENTIONS.md](docs/API_CONVENTIONS.md) — URL·HTTP 메서드·JSON·날짜·금액·null 규칙, 에러 응답 형식, 예시 요청/응답
- 개별 API 명세는 springdoc(Swagger)으로 자동 생성할 예정입니다. 도입 후 <http://localhost:8080/swagger-ui/index.html> 에서 확인합니다.

## 관련 문서

- 기능명세서 `모아독_기능명세서_v0_4.xlsx`, 유스케이스·화면명세서 `모아독_유스케이스_기능_화면명세서_v0_3.docx`
- 기능 ID(`FN-xx`)·화면 ID(`SCR-xx`)·결정 사항(`D-xx`)은 위 명세서 기준입니다.

## 브랜치·커밋 규칙 요약

| 브랜치 | 용도 |
| --- | --- |
| `main` | 시연용. 주차 마감 때 `develop → main` PR로만 반영 |
| `develop` | 개발 통합 브랜치. 모든 작업 PR의 대상 |
| `feature/FN-xx-설명` | 기능 개발 (예: `feature/FN-08-subscription-api`) |
| `fix/FN-xx-설명` | 버그 수정 (예: `fix/FN-12-monthly-rate`) |

- 작업 전 `develop` 최신화(`git pull`) → `develop`에서 브랜치 생성 → `develop`으로 PR → **같은 파트(BE) 팀원 1명 승인** 후 merge
- 커밋 메시지: `feat` / `fix` / `docs` / `refactor` / `test` / `chore` + 한국어 설명 (예: `feat: 구독 수동 등록 API 구현 (FN-08)`)
- 이슈·PR 제목에 기능명세서 FN 번호 표기

자세한 규칙은 [CONTRIBUTING.md](CONTRIBUTING.md)를 참고하세요.
