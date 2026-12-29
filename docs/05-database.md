# DB 연동 (MySQL)

MySQL을 Docker Compose로 실행하고 앱과 연결합니다.

## 실행과 접속 주소

`docker-compose.yml`을 읽어 MySQL 컨테이너를 만듭니다. 데이터는 `spring_mysql_data` 볼륨에 저장되어 앱을 다시 배포해도 남습니다.

```powershell
docker compose up -d
```

앱은 실행하는 곳에 따라 접속하는 DB 주소가 달라집니다. `application.yml`은 `DB_HOST`, `DB_PORT` 값이 있으면 그 값을 쓰고, 없으면 `localhost:3307`을 씁니다.

```yaml
spring:
  datasource:
    url: jdbc:mysql://${DB_HOST:localhost}:${DB_PORT:3307}/leebape92
```

| 실행하는 곳 | DB 주소 | 정하는 곳 |
|---|---|---|
| 내 PC (9091, DBeaver) | `localhost:3307` | `application.yml`의 기본값 |
| 앱 컨테이너 (blue, green) | `spring-mysql:3306` | `Jenkinsfile`의 `-e DB_HOST`, `-e DB_PORT` |
| Jenkins의 Test 단계 | H2 (메모리) | `src/test/resources/application.yml` |

| build.gradle에 추가한 줄 | 의미 |
|---|---|
| `implementation '...:spring-boot-starter-data-jpa'` | 자바 코드로 DB에 저장하고 조회하는 기능 |
| `runtimeOnly 'com.mysql:mysql-connector-j'` | 자바가 MySQL과 통신하게 해주는 드라이버 |
| `testRuntimeOnly 'com.h2database:h2'` | MySQL에 접속할 수 없는 Jenkins의 Test 단계에서 쓰는 임시 DB |

## Test 단계에서 DB 접속 실패 (Connection refused)

Jenkins는 `spring-network` 밖에 있어 MySQL에 접속할 수 없으므로 테스트는 H2로 합니다. H2 설정 파일은 `src/test/java/resources`가 아니라 `src/test/resources`에 있어야 합니다. 위치가 틀려도 내 PC에서는 MySQL에 접속되어 성공하기 때문에 Jenkins에서만 실패합니다.

---

이전: [재생성 배포와 롤백](04-rollback.md) | [README](../README.md) | 다음: [메일 알림 (Gmail)](06-mail.md)
