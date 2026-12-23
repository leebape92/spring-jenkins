pipeline {
    agent any
	
    triggers {
        pollSCM('TZ=Asia/Seoul\n30 8,12,17,19 * * *')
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
            steps {
                sh 'docker build -t $IMAGE_NAME:build-$BUILD_NUMBER .'
            }
        }

        stage('Deploy') {
            steps {
                sh 'docker rm -f $CONTAINER_NAME || true'
                sh 'docker run -d --name $CONTAINER_NAME --restart unless-stopped -p 8081:8080 $IMAGE_NAME:build-$BUILD_NUMBER'
            }
        }

        stage('Check') {
            steps {
                sh 'curl -fsS --retry 15 --retry-delay 2 --retry-all-errors http://host.docker.internal:8081/hello'
            }
        }
    }
}