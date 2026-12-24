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
                sh 'docker inspect -f "{{.Config.Image}}" $CONTAINER_NAME > previous-image.txt || true'
                sh 'docker rm -f $CONTAINER_NAME || true'
                sh 'docker run -d --name $CONTAINER_NAME --restart unless-stopped -p 8081:8080 $IMAGE_NAME:build-$BUILD_NUMBER'
                sh 'curl -fsS --retry 15 --retry-delay 2 --retry-all-errors http://host.docker.internal:8081/hello'
            }
            post {
                failure {
                    sh '''
                        PREVIOUS_IMAGE=$(cat previous-image.txt)
                        if [ -z "$PREVIOUS_IMAGE" ]; then
                            echo "No previous version"
                            exit 0
                        fi
                        docker logs --tail 50 $CONTAINER_NAME || true
                        docker rm -f $CONTAINER_NAME || true
                        docker run -d --name $CONTAINER_NAME --restart unless-stopped -p 8081:8080 $PREVIOUS_IMAGE
                        echo "Rollback: $PREVIOUS_IMAGE"
                    '''
                }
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
    }
}