# 궁금했던 점과 명령어

실습하면서 겪은 문제와 자주 쓰는 명령어입니다. DB 접속 에러는 [DB 연동](05-database.md)에 있습니다.

## Jenkins에 표시되는 시간이 9시간 느림

<img src="images/jenkins-time-utc.png" alt="오후 4시 44분 빌드가 오전 7:44로 표시됨" width="440">

*오후 4시 44분 빌드가 오전 7:44로 표시됨*

Jenkins가 UTC로 표시하기 때문입니다. 오른쪽 위 사람 아이콘 → **Preferences** → Time Zone에서 `Asia/Seoul`을 선택합니다. 화면 표시만 바뀌므로 `Jenkinsfile`의 `TZ=Asia/Seoul`은 그대로 둡니다.

## 시간표를 바꿨는데 적용되지 않음

시간표는 GitHub의 `Jenkinsfile`과 Jenkins 내부 설정 두 곳에 있습니다. Jenkins는 빌드할 때만 `Jenkinsfile`을 읽어 내부 설정을 바꿉니다. 바로 적용하려면 push한 뒤 지금 빌드를 누릅니다.

## 배포가 겹치면 충돌이 날 수 있음

`cron` 시간과 지금 빌드가 겹치거나 지금 빌드를 연속으로 누르면 빌드가 동시에 실행되어 `Conflict. The container name "/spring-jenkins" is already in use` 에러가 날 수 있습니다. `disableConcurrentBuilds()`를 넣으면 실행 중인 빌드가 끝날 때까지 기다립니다.

## host.docker.internal을 쓰는 이유

Jenkins 컨테이너 안에서 `localhost`는 내 PC가 아니라 Jenkins 자신입니다. 컨테이너 안에서 PC로 접근할 때는 `host.docker.internal`을 씁니다. 재생성 배포의 응답 확인에 사용했습니다.

## 개발용 포트를 application.yml에 적으면 안 되는 이유

`server.port`를 `application.yml`에 적으면 jar에 함께 들어가 컨테이너 안의 앱도 그 포트로 켜집니다. Nginx는 8080으로 접속하므로 배포가 실패합니다. IDE의 실행 인자나 아래 명령으로 지정합니다.

```powershell
.\gradlew.bat bootRun "--args=--server.port=9091"
```

## docker run과 docker start의 차이

| 명령 | 하는 일 | 언제 |
|---|---|---|
| `docker run` | 컨테이너를 새로 만들고 켬 | 처음 만들 때, 배포할 때 |
| `docker start` | 이미 있는 컨테이너를 켬 | 꺼진 것을 다시 켤 때, 재부팅 후 |

## 자주 쓰는 명령어

| 명령 | 하는 일 |
|---|---|
| `docker ps` | 실행 중인 컨테이너 확인 |
| `docker images spring-jenkins-image` | 앱 이미지 목록 확인 |
| `docker rmi 이름:태그` | 이미지 삭제 |
| `docker logs spring-nginx` | 컨테이너 로그 확인 |
| `docker exec -it jenkins bash` | 컨테이너 안으로 들어가기 (나올 때는 `exit`) |
| `docker network ls` | 네트워크 목록 확인 |
| `docker network inspect spring-network -f "{{range .Containers}}{{.Name}} {{end}}"` | 네트워크에 연결된 컨테이너 확인 |
| `docker network connect spring-network 컨테이너명` | 기존 컨테이너를 네트워크에 추가 |
| `docker network rm spring-network` | 네트워크 삭제 (연결된 컨테이너가 없을 때 가능) |
| `git branch --show-current` | 현재 브랜치 확인 |

---

이전: [메일 알림 (Gmail)](06-mail.md) | [README](../README.md)
