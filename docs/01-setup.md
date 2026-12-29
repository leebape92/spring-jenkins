# 환경 구성

처음부터 따라 하면 로컬 PC에 전체 환경을 만들 수 있습니다.

Windows, Docker Desktop, PowerShell 기준입니다. 명령은 프로젝트 루트(`C:\workspace\spring-jenkins`)에서 실행합니다.

## 1. 앱을 Docker로 직접 실행해 보기

Jenkins가 나중에 자동으로 할 일을 먼저 손으로 해보는 단계입니다.

> **주의** 이 단계는 DB를 연결하기 전에 해본 내용입니다. 지금 코드는 MySQL에 접속해야 앱이 켜지므로 아래 명령만으로는 `/hello`가 응답하지 않습니다. 환경만 만들려면 2번부터 진행합니다.

```dockerfile
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY build/libs/*-SNAPSHOT.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
```

| Dockerfile | 의미 |
|---|---|
| `FROM eclipse-temurin:21-jre` | Java 21 실행 환경이 들어 있는 이미지를 바탕으로 시작 |
| `WORKDIR /app` | 컨테이너 안의 작업 폴더를 `/app`으로 지정 |
| `COPY build/libs/*-SNAPSHOT.jar app.jar` | 빌드한 jar를 컨테이너의 `/app/app.jar`로 복사 |
| `EXPOSE 8080` | 앱이 8080 포트를 쓴다는 표시 |
| `ENTRYPOINT [...]` | 컨테이너가 켜질 때 실행할 명령 |

`COPY`가 jar를 쓰기 때문에 이미지보다 jar를 먼저 만들어야 합니다.

```powershell
.\gradlew.bat clean build
docker build -t spring-jenkins-image:1.0 .
docker run -d --name spring-jenkins -p 8081:8080 spring-jenkins-image:1.0
```

DB를 연결하기 전에는 http://localhost:8081/hello 가 응답하면 성공이었습니다.

## 2. Jenkins를 Docker로 띄우기

```dockerfile
FROM jenkins/jenkins:lts-jdk21
USER root
COPY --from=docker:28-cli /usr/local/bin/docker /usr/local/bin/docker
```

| jenkins/Dockerfile | 의미 |
|---|---|
| `FROM jenkins/jenkins:lts-jdk21` | Java 21이 포함된 공식 Jenkins 이미지에서 시작 |
| `USER root` | Docker에 접근할 수 있도록 root로 실행 |
| `COPY --from=docker:28-cli A B` | `docker:28-cli` 이미지의 A 파일을 내 이미지의 B 위치로 복사 |

```powershell
docker build -t jenkins-image:1.0 ./jenkins
docker run -d --name jenkins -p 8080:8080 -v jenkins_home:/var/jenkins_home -v /var/run/docker.sock:/var/run/docker.sock jenkins-image:1.0
```

| 옵션 | 의미 |
|---|---|
| `-p 8080:8080` | Jenkins 화면 접속용 포트 |
| `-v jenkins_home:/var/jenkins_home` | 설정과 작업 기록을 볼륨에 저장해서, 컨테이너를 지워도 남게 함 |
| `-v /var/run/docker.sock:...` | Jenkins가 내 PC의 Docker를 조작할 수 있게 연결 |

초기 비밀번호를 확인한 뒤 http://localhost:8080 에서 추천 플러그인을 설치하고 관리자 계정을 만듭니다.

```powershell
docker exec jenkins cat /var/jenkins_home/secrets/initialAdminPassword
```

> **주의** root 실행과 `docker.sock` 연결은 Jenkins에 내 PC의 Docker 전체 권한을 주는 설정입니다. 로컬 실습용으로만 사용하고 외부에 공개하지 않습니다.

## 3. GitHub에 올리기

저장소를 Public으로 만들면 Jenkins가 로그인 정보 없이 코드를 가져올 수 있습니다. Private이면 토큰이 필요합니다.

```powershell
git init -b main
git add .
git update-index --chmod=+x gradlew
git commit -m "first commit"
git remote add origin https://github.com/leebape92/spring-jenkins.git
git push -u origin main
```

`gradlew`는 Jenkins가 리눅스에서 실행하는 파일이라, `git update-index --chmod=+x`로 실행 권한을 기록해 두어야 합니다.

## 4. Jenkins 작업 만들기

**새로운 Item**을 누르고 이름 `spring-jenkins-pipeline`을 입력한 뒤 **Pipeline**을 선택합니다.

<img src="images/jenkins-new-item.png" alt="새로운 Item에서 Pipeline 선택" width="520">

*새로운 Item에서 Pipeline 선택*

만들어진 작업을 누르고 왼쪽 메뉴의 **Configure**로 들어갑니다.

<img src="images/jenkins-dashboard.png" alt="대시보드에 추가된 작업" width="700">

*대시보드에 추가된 작업*

<img src="images/jenkins-job-menu.png" alt="작업 화면의 Configure와 지금 빌드" width="700">

*작업 화면의 Configure와 지금 빌드*

Pipeline 영역에서 어떤 저장소의 어떤 파일을 읽을지 정합니다.

<img src="images/jenkins-pipeline-scm.png" alt="Definition, SCM, Repository URL 설정" width="680">

*Definition, SCM, Repository URL 설정*

<img src="images/jenkins-branch-script.png" alt="Branch Specifier와 Script Path 설정" width="680">

*Branch Specifier와 Script Path 설정*

| 항목 | 값 |
|---|---|
| Definition | `Pipeline script from SCM` |
| SCM | `Git` |
| Repository URL | `https://github.com/leebape92/spring-jenkins.git` |
| Branch Specifier | `*/main` |
| Script Path | `Jenkinsfile` |

## 5. 네트워크와 Nginx

Nginx와 앱이 이름으로 서로를 찾을 수 있도록 같은 네트워크에 넣습니다. 이 네트워크가 없으면 이름을 찾지 못해 502 에러가 납니다.

```nginx
# nginx/default.conf
server {
    listen 80;
    resolver 127.0.0.11 valid=5s;
    include /etc/nginx/conf.d/active.inc;

    location / {
        proxy_pass http://$active:8080;
        ...
    }
}

# nginx/active.inc
set $active spring-jenkins;
```

| 설정 | 의미 |
|---|---|
| `proxy_pass http://$active:8080` | 받은 요청을 `$active` 컨테이너로 전달 |
| `resolver 127.0.0.11` | 컨테이너 이름을 주소로 바꿔주는 Docker 내부 DNS |
| `active.inc` | 무중단의 핵심. Jenkins가 이 한 줄만 바꿔서 버전을 전환 |

앞에서 직접 실행해 본 `spring-jenkins` 컨테이너가 있으면 8081을 쓰고 있으므로 먼저 지웁니다.

```powershell
docker network create spring-network
docker rm -f spring-jenkins
docker build -t spring-nginx-image:1.0 ./nginx
docker run -d --name spring-nginx --restart unless-stopped --network spring-network -p 8081:80 spring-nginx-image:1.0
```

`-p 8081:80`은 `내 PC의 포트:컨테이너 안의 포트`입니다. 이 시점에는 앱이 없어 502가 나오며, 아래에서 첫 배포를 하면 정상 응답합니다.

## 6. MySQL 실행

앱이 켜질 때 DB에 접속하므로 첫 배포 전에 실행합니다. 자세한 내용은 [DB 연동](05-database.md)에 있습니다.

```powershell
docker compose up -d
```

## 7. 첫 배포와 확인

실패 메일을 받으려면 [메일 알림](06-mail.md)을 먼저 설정합니다. Jenkins에서 **지금 빌드**를 누르고 `SUCCESS`가 되면 확인합니다.

| API | 주소 | 하는 일 |
|---|---|---|
| `GET /hello` | http://localhost:8081/hello | 배포 확인용. 배포할 때 Jenkins도 새 앱의 `/hello`를 확인 |
| `POST /saveMemo` | http://localhost:8081/saveMemo | 메모 저장 |
| `GET /findAllMemo` | http://localhost:8081/findAllMemo | 전체 메모 조회 |

```powershell
Invoke-RestMethod -Method Post -Uri http://localhost:8081/saveMemo -ContentType "application/json; charset=utf-8" -Body '{"content":"첫 번째 메모"}'
```

## 8. PC를 켜면 자동으로 시작하기

Docker Desktop의 Settings → General에서 **Start Docker Desktop when you sign in to your computer**를 켭니다. Windows에 로그인하면 Docker Desktop이 켜지고, 자동 시작 정책이 있는 컨테이너가 시작됩니다.

```powershell
docker update --restart unless-stopped jenkins
docker inspect -f "{{.HostConfig.RestartPolicy.Name}}" jenkins
```

| 정책 | PC 재부팅 후 | 앱이 오류로 꺼졌을 때 | docker stop 후 재부팅 |
|---|---|---|---|
| `no` (기본값) | 꺼진 상태 | 꺼진 상태 | 꺼진 상태 |
| `always` | 자동 시작 | 자동 시작 | 자동 시작 |
| `unless-stopped` | 자동 시작 | 자동 시작 | 꺼진 상태 유지 |

앱 컨테이너는 배포할 때마다 새로 만들어지므로 `docker update`가 아니라 `Jenkinsfile`의 `docker run`에 `--restart` 옵션을 넣습니다.

---

[README](../README.md) | 다음: [파이프라인](02-pipeline.md)
