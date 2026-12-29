# 무중단 배포 (블루-그린)

현재 `Jenkinsfile`이 사용하는 배포 방식입니다.

## 배포 흐름

기존 앱(blue)을 켜 둔 채 새 앱(green)을 옆에 띄우고, 정상인 것을 확인한 뒤 Nginx의 방향만 바꿉니다. 다음 배포에서는 반대로 바뀝니다.

<img src="images/flow-blue-green.png" alt="블루-그린 배포 흐름" width="520">

*블루-그린 배포 흐름*

아래 표는 blue가 사용 중일 때 green을 배포하는 경우입니다.

| 그림의 상자 | 코드 위치 | 실제로 일하는 코드 | 설명 |
|---|---|---|---|
| 현재 앱 확인, 새 이름 결정 | 1번 | `ACTIVE=$(docker exec $NGINX_NAME awk ...)`, `if [ ... ]; then NEXT=...` | ACTIVE는 blue, NEXT는 green이 됨 |
| 새 앱을 옆에 실행 | 2번 | `docker rm -f $NEXT`, `docker run -d --name $NEXT ...` | 남아 있던 green을 치우고 새로 실행. blue도 계속 실행 중 |
| 새 앱의 /hello가 응답하나? | 3번 | `docker exec $NGINX_NAME curl ... http://$NEXT:8080/hello` | Nginx 안에서 green에 직접 접속해 확인 |
| 성공: 새 앱으로 접속 전환 | 4번 | `sed -i "s/$ACTIVE;/$NEXT;/" ...`, `nginx -t`, `nginx -s reload` | 이름을 green으로 변경, 문법 검사, 설정 다시 읽기 |
| 처리 중인 요청 기다리기 | 5번 | `sleep 5` | blue가 처리하던 요청이 끝나도록 5초 대기 |
| 기존 앱 삭제 | 5번 | `docker rm -f $ACTIVE` | blue 삭제 |
| Cleanup으로 이동 | `stage('Cleanup')` | `tail -n +6` | 최근 이미지 5개만 보관 |
| 실패: 새 앱만 삭제 | 3번의 `if` 안 | `docker logs --tail 50 $NEXT`, `docker rm -f $NEXT` | green의 로그를 남기고 삭제 |
| 배포 중단, 기존 앱 유지 | 3번의 `if` 안 | `exit 1` | 4번, 5번을 실행하지 않고 끝냄 |
| 빌드 실패 메일 | 맨 아래 `post`의 `failure` | `mail to: env.NOTIFY_EMAIL, ...` | 실패 메일 발송 |

## 배포할 때마다 바뀌는 이름

| 배포 | 기존 앱 | 새로 만드는 앱 |
|---|---|---|
| 첫 번째 | `spring-jenkins` | `spring-jenkins-blue` |
| 두 번째 | `spring-jenkins-blue` | `spring-jenkins-green` |
| 세 번째 | `spring-jenkins-green` | `spring-jenkins-blue` |

## 새 앱을 실행하는 명령

```bash
docker run -d --name $NEXT --restart unless-stopped --network $NETWORK_NAME -e DB_HOST=spring-mysql -e DB_PORT=3306 $IMAGE_NAME:build-$BUILD_NUMBER
```

| 옵션 | 의미 |
|---|---|
| `--name $NEXT` | 컨테이너 이름을 blue 또는 green으로 지정 |
| `--restart unless-stopped` | 재부팅하거나 앱이 꺼지면 자동으로 다시 시작 |
| `--network $NETWORK_NAME` | `spring-network`에 넣어 Nginx, MySQL과 이름으로 통신 |
| `-e DB_HOST`, `-e DB_PORT` | 접속할 DB 주소를 앱에 전달 |
| `-p` 없음 | PC의 8081은 Nginx가 쓰므로, 두 앱을 동시에 띄워도 충돌하지 않음 |

## 스크립트에 자주 나오는 표현

- `$(...)`: 괄호 안 명령의 결과를 변수에 저장
- `if ! 명령`: 명령이 실패하면 실행
- `|| true`: 실패해도 멈추지 않고 계속 진행
- `exit 1`: 실패로 끝내기. Jenkins가 이것을 보고 빌드를 FAILURE로 처리

## 끊기지 않는지 확인하기

PowerShell에서 아래 명령을 실행해 두고 지금 빌드를 누릅니다. 배포가 끝날 때까지 `200`만 나오면 성공입니다.

```powershell
while ($true) { curl.exe -s -o NUL -w "%{http_code} " http://localhost:8081/hello; Start-Sleep -Milliseconds 500 }
```

<img src="images/zero-downtime-200.png" alt="배포 중에도 200만 응답" width="760">

*배포 중에도 200만 응답*

Nginx가 지금 어느 앱으로 보내는지는 이렇게 확인합니다.

```powershell
docker exec spring-nginx cat /etc/nginx/conf.d/active.inc
```

## 주의할 점

- Nginx 컨테이너를 지우고 다시 만들면 `active.inc`가 이미지에 들어 있던 처음 값(`spring-jenkins`)으로 돌아가 접속이 안 됩니다. 이때는 지금 빌드로 다시 배포합니다.
- 5초보다 오래 걸리는 요청은 이전 앱을 지울 때 끊길 수 있습니다.

---

이전: [파이프라인](02-pipeline.md) | [README](../README.md) | 다음: [재생성 배포와 롤백](04-rollback.md)
