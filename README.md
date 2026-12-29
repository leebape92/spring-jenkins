# spring-jenkins

프로젝트에서 자동 빌드를 사용하고 Docker 환경에서 컨테이너를 띄워 연결했던 경험을 바탕으로 만들게 되었습니다.

로컬 PC 한 대에서 Spring Boot 앱의 빌드, 테스트, 배포를 Docker와 Jenkins로 자동화했습니다.

## 사용 기술

| 항목 | 버전 |
|---|---|
| Spring Boot | 4.1.4 (Web MVC, Data JPA) |
| Java | 21 |
| Gradle | 9.9.4 (Wrapper) |
| Jenkins | `jenkins/jenkins:lts-jdk21` |
| Nginx | `nginx:stable-alpine` |
| MySQL | `mysql:8.4` |
| 테스트용 DB | H2 (메모리) |

## 주요 기능

- push하면 5분 안에 자동으로 빌드와 테스트
- 정해진 시간 또는 지금 빌드를 눌렀을 때 배포
- Nginx를 이용한 블루-그린 무중단 배포
- 새 버전이 고장 나면 기존 버전을 그대로 유지
- 최근 이미지 5개만 남기고 자동 정리
- 빌드 실패와 복구를 메일로 알림
- PC를 켜면 컨테이너 자동 시작

## 상세 문서

| 문서 | 내용 |
|---|---|
| [환경 구성](docs/01-setup.md) | Docker, Jenkins, GitHub, Nginx 설치부터 첫 배포까지 |
| [파이프라인](docs/02-pipeline.md) | Jenkinsfile 단계별 설명, 자동 실행, 이미지 정리 |
| [무중단 배포](docs/03-blue-green.md) | Nginx를 이용한 블루-그린 배포 |
| [재생성 배포와 롤백](docs/04-rollback.md) | 이전에 쓰던 배포 방식과 롤백 결과 |
| [DB 연동](docs/05-database.md) | MySQL 실행, 실행 위치별 접속 주소, 테스트용 H2 |
| [메일 알림](docs/06-mail.md) | Gmail 앱 비밀번호와 Jenkins 메일 설정 |
| [궁금했던 점과 명령어](docs/07-troubleshooting.md) | 겪은 문제와 해결 방법, 자주 쓰는 명령어 |

## 전체 구조

사용자가 접속하는 길과 Jenkins가 배포하는 길은 서로 다릅니다. 두 길은 Nginx 안의 `active.inc` 파일에서 만납니다. Jenkins가 이 파일을 바꾸면 Nginx가 새 앱으로 요청을 보냅니다.

```text
[접속] 브라우저 → PC 8081 → spring-nginx(80) → spring-jenkins-blue 또는 green(8080) → spring-mysql(3306)
                            └───────────────────── spring-network ─────────────────────┘

[배포] git push → GitHub ← Jenkins(8080)가 확인 → 빌드, 테스트
       cron 또는 지금 빌드 → Jenkins가 Docker에 명령 → 새 앱 실행 → active.inc 변경 → 이전 앱 삭제
```

| 구분 | 주소 | 실행 방법 |
|---|---|---|
| Jenkins | http://localhost:8080 | Docker 컨테이너 `jenkins` |
| 배포된 앱 | http://localhost:8081 | Docker 컨테이너 `spring-nginx`가 받아 `spring-jenkins-blue` 또는 `green`으로 전달 |
| 개발 중 확인 | http://localhost:9091 | IDE나 Gradle로 직접 실행 |
| MySQL | localhost:3307 | Docker 컨테이너 `spring-mysql` (컨테이너끼리는 `spring-mysql:3306`) |

## 파이프라인

<img src="docs/images/flow-pipeline.png" alt="파이프라인 전체 흐름" width="560">

*파이프라인 전체 흐름*

push하면 빌드와 테스트까지만 하고, 배포는 정해진 시간이나 직접 눌렀을 때만 합니다.

| 빌드가 시작된 이유 | Console Output 첫 줄 | 빌드, 테스트 | 배포 |
|---|---|---|---|
| push (`pollSCM`) | `Started by an SCM change` | ✅ | ❌ 건너뜀 |
| 정해진 시간 (`cron`) | `Started by timer` | ✅ | ✅ |
| 지금 빌드 클릭 | `Started by user 관리자` | ✅ | ✅ |

## 무중단 배포

기존 앱(blue)을 켜 둔 채 새 앱(green)을 옆에 띄우고, 정상인 것을 확인한 뒤 Nginx의 방향만 바꿉니다. 새 앱이 응답하지 않으면 새 앱만 지우고 기존 앱을 그대로 유지합니다.

<img src="docs/images/flow-blue-green.png" alt="블루-그린 배포 흐름" width="520">

*블루-그린 배포 흐름*

## API

| API | 주소 | 하는 일 |
|---|---|---|
| `GET /hello` | http://localhost:8081/hello | 배포 확인용. 배포할 때 Jenkins도 새 앱의 `/hello`를 확인 |
| `POST /saveMemo` | http://localhost:8081/saveMemo | 메모 저장 |
| `GET /findAllMemo` | http://localhost:8081/findAllMemo | 전체 메모 조회 |

## 파일 구조

```text
spring-jenkins
├── Jenkinsfile                  # 파이프라인 (무중단 배포)
├── Jenkinsfile_Recreate         # 이전 재생성 배포 버전 (참고용)
├── Dockerfile                   # 스프링 앱 이미지
├── docker-compose.yml           # MySQL 컨테이너
├── build.gradle                 # 라이브러리, 빌드 설정
├── settings.gradle              # 프로젝트 이름
├── gradlew, gradlew.bat         # Gradle 실행 파일
├── gradle/wrapper/              # Gradle 버전 정보
├── docs/                        # 영역별 상세 문서와 캡처 이미지
├── jenkins/
│   └── Dockerfile               # Jenkins 이미지 (docker 명령 추가)
├── nginx/
│   ├── Dockerfile               # Nginx 이미지
│   ├── default.conf             # 요청 전달 설정
│   └── active.inc               # 현재 사용 중인 앱 이름
└── src/
    ├── main/
    │   ├── java/com/example/demo/
    │   │   ├── SpringJenkinsApplication.java
    │   │   ├── HelloController.java          # 배포 확인용 API
    │   │   └── memo/                         # 메모 API (controller, entity, repository)
    │   └── resources/application.yml         # MySQL 접속 설정
    └── test/
        ├── java/com/example/demo/SpringJenkinsApplicationTests.java
        └── resources/application.yml         # 테스트용 H2 설정
```
