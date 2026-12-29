# 파이프라인

`Jenkinsfile`의 각 단계가 하는 일과, 빌드가 시작되는 조건을 설명합니다.

## CI/CD란

- **CI (지속적 통합)**: 코드를 자주 합치고, 그때마다 자동으로 빌드와 테스트를 돌려 문제를 일찍 찾습니다.
- **CD (지속적 제공/배포)**: 테스트를 통과한 코드를 언제든 배포할 수 있는 상태로 유지합니다. 운영 배포 직전에 사람이 승인하면 제공(Delivery), 운영 배포까지 자동이면 배포(Deployment)입니다.

## 전체 흐름

<img src="images/flow-pipeline.png" alt="파이프라인 전체 흐름" width="560">

*파이프라인 전체 흐름*

| 그림의 상자 | Jenkinsfile 위치 | 실제로 일하는 코드 | 설명 |
|---|---|---|---|
| pollSCM | `triggers` | `pollSCM('H/5 * * * *')` | 5분마다 확인해서 새 커밋이 있으면 시작 |
| cron | `triggers` | `cron('TZ=Asia/Seoul\n0,30 * * * *')` | 매시 정각, 30분에 시작 |
| 지금 빌드 | 코드 없음 | Jenkins 화면의 버튼 | 직접 눌러서 시작 |
| Build | `stage('Build')` | `./gradlew clean bootJar` | 코드를 jar로 만듦 |
| Test | `stage('Test')` | `./gradlew test` | 테스트 실행 후 결과 기록 |
| when 조건 | Docker Build, Deploy, Cleanup의 `when` | `triggeredBy 'TimerTrigger'`, `triggeredBy cause: 'UserIdCause'` | cron 또는 지금 빌드인지 확인 |
| 배포 건너뜀 | 코드 없음 | `when` 조건이 맞지 않은 결과 | pollSCM이면 세 단계를 건너뜀 |
| Docker Build | `stage('Docker Build')` | `docker build -t $IMAGE_NAME:build-$BUILD_NUMBER .` | jar로 이미지 생성 |
| Deploy | `stage('Deploy')` | [무중단 배포](03-blue-green.md) 참고 | 기존 앱을 새 앱으로 교체 |
| Cleanup | `stage('Cleanup')` | `docker images ... \| xargs -r docker rmi` | 최근 5개를 뺀 이미지 삭제 |
| 마지막 post | 맨 아래 `post`의 `failure`, `fixed` | `mail to: env.NOTIFY_EMAIL, ...` | 실패 또는 복구됐을 때 메일 발송 |

## 빌드와 배포 구분

push하면 빌드와 테스트까지만 하고, 배포는 정해진 시간이나 직접 눌렀을 때만 합니다. Console Output의 첫 줄로 무엇이 빌드를 시작했는지 알 수 있습니다.

| 빌드가 시작된 이유 | Console Output 첫 줄 | 빌드, 테스트 | 배포 |
|---|---|---|---|
| push (`pollSCM`) | `Started by an SCM change` | ✅ | ❌ 건너뜀 |
| 정해진 시간 (`cron`) | `Started by timer` | ✅ | ✅ |
| 지금 빌드 클릭 | `Started by user 관리자` | ✅ | ✅ |

```groovy
when {
    anyOf {
        triggeredBy 'TimerTrigger'         // cron으로 시작했을 때
        triggeredBy cause: 'UserIdCause'   // "지금 빌드"를 눌렀을 때
    }
}
```

<img src="images/build-only-by-scm.png" alt="push로 시작된 빌드. 빌드는 성공했고 배포는 하지 않은 상태" width="420">

*push로 시작된 빌드. 빌드는 성공했고 배포는 하지 않은 상태*

## 빌드와 테스트 (CI)

<img src="images/jenkinsfile-ci.png" alt="처음 만든 Jenkinsfile" width="380">

*처음 만든 Jenkinsfile*

| 부분 | 의미 |
|---|---|
| `pipeline` | Jenkins가 할 일 전체 |
| `agent any` | 사용 가능한 아무 Jenkins 실행기에서 실행 |
| `stage('Build')` | 화면에 표시되는 단계 이름 |
| `sh '...'` | 리눅스 명령 실행. Jenkins가 리눅스라서 `gradlew.bat`이 아니라 `./gradlew` 사용 |
| `clean bootJar` | 이전 결과를 지우고 실행용 jar 생성 |
| `post { always { junit ... } }` | 테스트가 성공하든 실패하든 결과를 Jenkins 화면에 표시 |

## 이미지 생성과 배포 (CD)

<img src="images/jenkinsfile-cd.png" alt="Docker Build, Deploy, Check를 추가한 Jenkinsfile" width="620">

*Docker Build, Deploy, Check를 추가한 Jenkinsfile*

| 추가된 부분 | 의미 |
|---|---|
| `environment` | 이미지와 컨테이너 이름을 변수로 정해 둠 |
| `$BUILD_NUMBER` | Jenkins 빌드 번호. 2번째 빌드면 이미지가 `spring-jenkins-image:build-2`가 됨 |
| `docker rm -f ...` | 기존 앱 컨테이너 삭제. 이름과 8081 포트를 비워야 새로 띄울 수 있음 |
| `\|\| true` | 지울 컨테이너가 없어도 실패로 처리하지 않음 |
| `Check` | 앱이 켜질 때까지 재시도하며 응답 확인. 끝까지 응답이 없으면 빌드 실패 |

## 자동 실행 (Poll SCM, cron)

GitHub은 내 PC의 `localhost`에 접속할 수 없으므로, Jenkins가 주기적으로 GitHub에 변경이 있는지 확인하는 Poll SCM을 사용했습니다. `triggers`는 빌드할 때 등록되므로, 추가한 뒤 지금 빌드를 한 번 눌러야 합니다. 등록되면 왼쪽 메뉴에 **Git Polling Log**가 생깁니다.

<img src="images/git-polling-log.png" alt="Git Polling Log" width="700">

*Git Polling Log*

<img src="images/auto-build-scm.png" alt="push만으로 시작된 빌드 (Started by an SCM change)" width="520">

*push만으로 시작된 빌드 (Started by an SCM change)*

특정 시간에만 실행하려면 시간대와 시간표를 함께 적습니다.

```groovy
cron('TZ=Asia/Seoul\n0 8,12,15,19 * * *')
```

| 부분 | 의미 |
|---|---|
| `TZ=Asia/Seoul` | 한국 시간 기준 |
| `\n` | 줄바꿈. 시간대와 시간표를 구분하므로 꼭 필요 |
| `0` | 0분 |
| `8,12,15,19` | 8시, 12시, 15시, 19시 |
| `* * *` | 매일, 매월, 모든 요일 |

## 오래된 이미지 정리

빌드마다 이미지가 쌓이므로 최근 5개만 남기고 지웁니다. 직접 만든 `1.0`은 지우지 않습니다.

| 명령 | 의미 |
|---|---|
| `docker images ...` | 앱 이미지의 태그 목록 가져오기 |
| `grep "^build-"` | Jenkins가 만든 `build-번호`만 고르기 |
| `sort -t- -k2 -nr` | 번호가 큰 것(최신)부터 정렬 |
| `tail -n +6` | 최신 5개를 건너뛰고 6번째부터 고르기 |
| `sed ...` | 태그 앞에 이미지 이름 붙이기 |
| `xargs -r docker rmi` | 고른 이미지 삭제. 대상이 없으면 실행하지 않음 |
| `\|\| true` | 정리에 실패해도 배포는 성공으로 처리 |

<img src="images/cleanup-before.png" alt="정리 전: build-2부터 build-11까지" width="520">

*정리 전: build-2부터 build-11까지*

<img src="images/cleanup-log.png" alt="Cleanup 단계의 로그" width="560">

*Cleanup 단계의 로그*

<img src="images/cleanup-after.png" alt="정리 후: 최근 5개와 1.0만 남음" width="520">

*정리 후: 최근 5개와 1.0만 남음*

## Dockerfile은 언제 쓰이나

`docker build`는 따로 지정하지 않으면 맨 끝의 `.`(현재 폴더)에서 `Dockerfile`을 자동으로 찾습니다.

| Jenkinsfile의 단계 | 실행하는 명령 | Dockerfile |
|---|---|---|
| Build | `./gradlew clean bootJar` | 안 씀 |
| Test | `./gradlew test` | 안 씀 |
| Docker Build | `docker build ...` | 루트 `Dockerfile`을 읽음 |
| Deploy | `docker run`, `docker exec`, `docker rm` | 안 씀 (만들어진 이미지를 사용) |
| Cleanup | `docker rmi` | 안 씀 |

---

이전: [환경 구성](01-setup.md) | [README](../README.md) | 다음: [무중단 배포 (블루-그린)](03-blue-green.md)
