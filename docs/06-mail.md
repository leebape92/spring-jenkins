# 메일 알림 (Gmail)

빌드가 실패하거나 복구되면 메일을 받습니다.

## 설정 방법

Google 계정에서 2단계 인증을 켠 뒤 https://myaccount.google.com/apppasswords 에서 앱 비밀번호를 만듭니다. 창을 닫으면 다시 볼 수 없으므로 바로 복사합니다.

<img src="images/google-app-password.png" alt="Google 앱 비밀번호 만들기" width="440">

*Google 앱 비밀번호 만들기*

Jenkins의 톱니바퀴 → **System**에서 보내는 주소, 받는 주소(`NOTIFY_EMAIL`), 메일 서버를 설정합니다. 비밀번호에는 Gmail 비밀번호가 아니라 앱 비밀번호를 넣습니다.

<img src="images/mail-jenkins-location.png" alt="Jenkins Location: 보내는 메일 주소" width="400">

*Jenkins Location: 보내는 메일 주소*

<img src="images/mail-env-variable.png" alt="Global properties: NOTIFY_EMAIL" width="360">

*Global properties: NOTIFY_EMAIL*

<img src="images/mail-smtp.png" alt="E-mail로 알려줌: smtp.gmail.com, SSL, 465" width="460">

*E-mail로 알려줌: smtp.gmail.com, SSL, 465*

| 조건 | 메일이 오는 때 |
|---|---|
| `failure` | 어느 단계든 실패했을 때 |
| `fixed` | 직전 빌드가 실패했고 이번에 성공했을 때 |

<img src="images/build-failed-log.png" alt="세미콜론을 지워 Build 단계에서 실패시킨 로그" width="700">

*세미콜론을 지워 Build 단계에서 실패시킨 로그*

<img src="images/mail-build-failed.png" alt="받은 빌드 실패 메일" width="440">

*받은 빌드 실패 메일*

## post는 위치에 따라 보는 범위가 다름

```groovy
pipeline {
    stages {
        stage('Build')  { ... }
        stage('Deploy') {
            ...
            post { ... }    // Deploy 단계의 결과만 봄
        }
    }
    post { ... }            // 파이프라인 전체의 결과를 봄
}
```

실패 메일을 `Build` 단계 안에 넣으면 `Test`나 `Deploy`에서 실패했을 때는 오지 않습니다. 맨 아래에 한 번만 쓰면 모든 단계의 실패를 알 수 있습니다.

---

이전: [DB 연동 (MySQL)](05-database.md) | [README](../README.md) | 다음: [궁금했던 점과 명령어](07-troubleshooting.md)
