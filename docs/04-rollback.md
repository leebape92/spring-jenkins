# 재생성 배포와 롤백

무중단 배포를 적용하기 전에 사용한 방식입니다. 지금은 사용하지 않고 참고용으로 남겨 두었습니다.

## 무중단 배포와 비교

무중단 배포를 적용하기 전에는 기존 앱을 지운 뒤 새 앱을 띄우는 재생성(Recreate) 방식이었습니다. 새 앱이 켜질 때까지 8081 접속이 끊깁니다.

<img src="images/flow-recreate-access.png" alt="재생성 배포에서 8081 접속이 끊기는 구간" width="560">

*재생성 배포에서 8081 접속이 끊기는 구간*

|  | 재생성 배포 | 무중단 배포 |
|---|---|---|
| 앱에 접속하는 방법 | PC의 8081로 직접 (`-p 8081:8080`) | Nginx가 네트워크를 통해 전달 (`--network`) |
| 배포 중 접속 | 새 앱이 켜질 때까지 끊김 | 끊기지 않음 |
| 새 앱이 고장 나면 | 이전 이미지로 다시 실행 (롤백) | 새 앱만 삭제. 기존 앱은 그대로 |

## 롤백

무중단 배포를 적용하기 전에 쓰던 방식이며, 전체 코드는 [Jenkinsfile_Recreate](../Jenkinsfile_Recreate)에 있습니다. 기존 앱을 지우기 전에 이미지 이름을 저장해 두고, 새 앱이 응답하지 않으면 그 이미지로 다시 실행합니다.

<img src="images/flow-recreate-deploy.png" alt="재생성 배포의 Deploy 상세 흐름" width="520">

*재생성 배포의 Deploy 상세 흐름*

| 그림의 상자 | Jenkinsfile 위치 | 실제로 일하는 코드 | 설명 |
|---|---|---|---|
| 이전 이미지 이름 저장 | `steps` 1번째 줄 | `docker inspect ... > previous-image.txt` | 롤백에 쓸 이름을 파일에 저장 |
| 기존 앱 삭제 | `steps` 2번째 줄 | `docker rm -f $CONTAINER_NAME` | 8081을 비움. 접속이 끊기기 시작 |
| 새 앱을 8081로 실행 | `steps` 3번째 줄 | `docker run -d ... -p 8081:8080 ...` | 새 이미지로 앱 실행 |
| /hello가 응답하나? | `steps` 4번째 줄 | `curl -fsS --retry 15 ... /hello` | 2초 간격으로 최대 15번 재시도 |
| 성공: 배포 완료 메일 | Deploy의 `post` → `success` | `mail to: env.NOTIFY_EMAIL, ...` | 배포 완료 메일 발송 |
| 실패: 고장 난 앱 삭제 | Deploy의 `post` → `failure` | `docker logs --tail 50 ...`, `docker rm -f ...` | 로그를 출력한 뒤 삭제 |
| 이전 이미지로 다시 실행 | Deploy의 `post` → `failure` | `docker run -d ... $PREVIOUS_IMAGE` | 롤백 |
| 빌드 실패 메일 | 맨 아래 `post` → `failure` | `mail to: env.NOTIFY_EMAIL, ...` | 실패 메일 발송. Cleanup은 건너뜀 |

`/hello`를 `/hello-broken`으로 바꿔 일부러 고장 낸 결과입니다. 빌드는 실패했지만 8081은 이전 버전(build-9)으로 복구되었습니다.

<img src="images/rollback-build-failed.png" alt="고장 난 버전을 배포한 #10" width="560">

*고장 난 버전을 배포한 #10*

<img src="images/rollback-log-1.png" alt="404가 반복되어 실패하고 롤백을 시작하는 로그" width="620">

*404가 반복되어 실패하고 롤백을 시작하는 로그*

<img src="images/rollback-log-2.png" alt="이전 버전 build-9로 복구한 로그" width="640">

*이전 버전 build-9로 복구한 로그*

| 순서 | 로그 | 의미 |
|---|---|---|
| 1 | `docker run ... build-10` | 고장 난 새 버전 배포 |
| 2 | `curl: (22) ... error: 404` 반복 | 여기서 실패 |
| 3 | `Post stage` | 실패 후 처리(`failure`) 시작 |
|  | `cat previous-image.txt` | 파일에 적어 둔 이전 버전 이름을 읽음 |
|  | `PREVIOUS_IMAGE=...build-9` | 읽은 값을 변수에 저장. 되돌릴 버전은 build-9 |
|  | `[ -z ...build-9 ]` | 값이 비어 있는지 검사. 값이 있으므로 롤백을 계속 진행 |
|  | `docker logs --tail 50 spring-jenkins` | 고장 난 build-10 앱의 로그를 마지막 50줄까지 출력 |
| 4 | `docker rm -f spring-jenkins` | 고장 난 build-10 삭제 |
| 5 | `docker run ... build-9` | 이전 버전 배포 (롤백) |
| 6 | `ERROR: script returned exit code 22` | 2번에서 실패했던 이유를 다시 출력 |
| 7 | `Finished: FAILURE` | 빌드 전체의 최종 결과 |

---

이전: [무중단 배포 (블루-그린)](03-blue-green.md) | [README](../README.md) | 다음: [DB 연동 (MySQL)](05-database.md)
