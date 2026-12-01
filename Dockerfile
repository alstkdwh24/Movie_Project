# 빌드 단계: JDK로 bootJar를 만든다(테스트는 CI·로컬에서 따로 돌린다)
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
# 의존성 다운로드를 소스 변경과 분리해 레이어 캐시를 살린다
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
# Windows에서 체크아웃하면 gradlew가 CRLF라 리눅스에서 실행되지 않으므로 줄바꿈을 고친다
RUN sed -i 's/\r$//' gradlew && chmod +x gradlew && ./gradlew dependencies --no-daemon > /dev/null
COPY src src
RUN ./gradlew bootJar -x test --no-daemon

# 실행 단계: JRE만 두어 이미지를 줄이고 root가 아닌 사용자로 실행한다
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 1001 app && mkdir -p /app/uploads /app/config && chown -R app /app
COPY --from=build /app/build/libs/*.jar app.jar
USER app
EXPOSE 8080
ENV TZ=Asia/Seoul
ENTRYPOINT ["java", "-jar", "app.jar"]
