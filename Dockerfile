# 빌드 단계: JDK로 bootJar를 만든다(테스트는 CI·로컬에서 따로 돌린다)
# jar는 CPU 구조와 무관하므로 빌드하는 기계의 플랫폼에서 돌린다. arm64 이미지를 x86 CI에서 만들 때 Gradle을 에뮬레이션으로 돌리지 않는다
FROM --platform=$BUILDPLATFORM eclipse-temurin:21-jdk AS build
WORKDIR /app
# 의존성 다운로드를 소스 변경과 분리해 레이어 캐시를 살린다
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
# Windows에서 체크아웃하면 gradlew가 CRLF라 리눅스에서 실행되지 않으므로 줄바꿈을 고친다
RUN sed -i 's/\r$//' gradlew && chmod +x gradlew && ./gradlew dependencies --no-daemon > /dev/null
COPY src src
RUN ./gradlew bootJar -x test --no-daemon \
    && mkdir -p /out/uploads /out/config && cp build/libs/*.jar /out/app.jar

# 실행 단계: JRE만 두어 이미지를 줄이고 root가 아닌 사용자(uid 1001)로 실행한다.
# 이 단계에는 RUN을 두지 않는다: arm64 이미지를 x86에서 만들 때 에뮬레이션(QEMU) 없이 만들어진다
FROM eclipse-temurin:21-jre
WORKDIR /app
# 업로드 폴더는 앱이 써야 하므로 1001 소유로, jar는 root 소유(앱이 고치지 못함)로 둔다
COPY --from=build --chown=1001:1001 /out/uploads /app/uploads
COPY --from=build --chown=1001:1001 /out/config /app/config
COPY --from=build /out/app.jar app.jar
USER 1001:1001
EXPOSE 8080
ENV TZ=Asia/Seoul HOME=/tmp
ENTRYPOINT ["java", "-jar", "app.jar"]
