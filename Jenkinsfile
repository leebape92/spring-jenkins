// 무중단 배포 버전
pipeline {
    agent any
    
	options {
        // 동시에 하나만 실행
        disableConcurrentBuilds()
    }

    triggers {
		// 5분마다 커밋 확인, 있으면 빌드와 테스트
        pollSCM('H/5 * * * *')
        
        // 매시 정각과 30분에 배포 테스트용
        cron('TZ=Asia/Seoul\n0,30 * * * *')
    }

    environment {
        IMAGE_NAME = 'spring-jenkins-image'
        CONTAINER_NAME = 'spring-jenkins'
        NGINX_NAME = 'spring-nginx'
        NETWORK_NAME = 'spring-network'
    }

    stages {
        stage('Build') {
            steps {
                sh './gradlew clean bootJar'
            }
        }

        stage('Test') {
            steps {
                sh './gradlew test'
            }
            post {
                always {
                    junit 'build/test-results/test/*.xml'
                }
            }
        }

        stage('Docker Build') {
            when {
                anyOf {
                    triggeredBy 'TimerTrigger'
                    triggeredBy cause: 'UserIdCause'
                }
            }
            steps {
                sh 'docker build -t $IMAGE_NAME:build-$BUILD_NUMBER .'
            }
        }

        stage('Deploy') {
            when {
                anyOf {
                    triggeredBy 'TimerTrigger'
                    triggeredBy cause: 'UserIdCause'
                }
            }
            steps {
                sh '''
                    # 1. 지금 쓰는 버전을 확인하고, 새 버전이 들어갈 자리 정하기
                    # active.inc를 읽어서 현재 앱 이름을 알아냄
                    ACTIVE=$(docker exec $NGINX_NAME awk '{print $3}' /etc/nginx/conf.d/active.inc | tr -cd 'a-z-')
                    if [ "$ACTIVE" = "$CONTAINER_NAME-blue" ]; then
                        NEXT=$CONTAINER_NAME-green
                    else
                        NEXT=$CONTAINER_NAME-blue
                    fi
                    echo "Deploy: $ACTIVE -> $NEXT"

                    # 2. 새 버전을 옆에 실행하기
                    docker rm -f $NEXT || true
                    docker run -d --name $NEXT --restart unless-stopped --network $NETWORK_NAME $IMAGE_NAME:build-$BUILD_NUMBER

                    # 3. 새 버전이 응답하지 않으면 지우고 중단하기
                    if ! docker exec $NGINX_NAME curl -fsS --retry 15 --retry-delay 2 --retry-all-errors http://$NEXT:8080/hello; then
                        docker logs --tail 50 $NEXT || true
                        docker rm -f $NEXT
                        echo "Deploy failed: keep $ACTIVE"
                        exit 1
                    fi

                    # 4. 접속을 새 버전으로 바꾸기
                    docker exec $NGINX_NAME sed -i "s/$ACTIVE;/$NEXT;/" /etc/nginx/conf.d/active.inc
                    docker exec $NGINX_NAME nginx -t
                    docker exec $NGINX_NAME nginx -s reload

                    # 5. 처리 중인 요청을 기다린 뒤 이전 버전 지우기
                    sleep 5
                    docker rm -f $ACTIVE || true
                '''
            }
            post {
                success {
                    mail to: env.NOTIFY_EMAIL,
                         subject: "[Jenkins] 배포 완료: ${env.JOB_NAME} #${env.BUILD_NUMBER}",
                         body: "배포가 완료됐습니다.\n확인: http://localhost:8081/hello"
                }
            }
        }

        stage('Cleanup') {
            when {
                anyOf {
                    triggeredBy 'TimerTrigger'
                    triggeredBy cause: 'UserIdCause'
                }
            }
            steps {
                sh '''
                    docker images $IMAGE_NAME --format "{{.Tag}}" \
                        | grep "^build-" \
                        | sort -t- -k2 -nr \
                        | tail -n +6 \
                        | sed "s/^/$IMAGE_NAME:/" \
                        | xargs -r docker rmi || true
                '''
            }
        }
    }

    // 메일기능
    post {
        success {
            mail to: env.NOTIFY_EMAIL,
                 subject: "[Jenkins] 배포 완료: ${env.JOB_NAME} #${env.BUILD_NUMBER}",
                 body: "배포가 완료됐습니다.\n확인: http://localhost:8081/hello"
        }
    }
    // 메일기능
    post {
		// 빌드가 실패하면 메일 보내기
        failure {
            mail to: env.NOTIFY_EMAIL,
                 subject: "[Jenkins] 빌드 실패: ${env.JOB_NAME} #${env.BUILD_NUMBER}",
                 body: "빌드가 실패했습니다.\n확인: ${env.BUILD_URL}console"
        }
        
        // 직전 빌드가 실패했고 이번에 성공했을 때
		fixed {
            mail to: env.NOTIFY_EMAIL,
                 subject: "[Jenkins] 빌드 복구: ${env.JOB_NAME} #${env.BUILD_NUMBER}",
                 body: "빌드가 다시 성공했습니다.\n확인: ${env.BUILD_URL}console"
        }
        
//        // 배포성공
//        success {
//            mail to: env.NOTIFY_EMAIL,
//                 subject: "[Jenkins] 배포 완료: ${env.JOB_NAME} #${env.BUILD_NUMBER}",
//                 body: "배포가 완료됐습니다.\n확인: http://localhost:8081/hello"
//        }
    }
    
}