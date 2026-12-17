# 공개 배포(Railway)용 이미지. 로컬 Eclipse/STS·gradlew 실행에는 쓰이지 않는다.
# 1단계: Gradle Wrapper로 실행 jar만 만든다(테스트는 MySQL이 필요해 여기서는 돌리지 않고 로컬·PR에서 돌린다).
FROM eclipse-temurin:17-jdk-jammy AS build
WORKDIR /src
# 의존성 캐시를 먼저 만든다(소스만 바뀌면 이 층을 다시 쓴다)
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
COPY app/build.gradle app/build.gradle
COPY data-builder/build.gradle data-builder/build.gradle
RUN chmod +x gradlew && ./gradlew --no-daemon -q :app:dependencies > /dev/null
COPY app/src app/src
COPY data-builder/src data-builder/src
COPY data/catalog data/catalog
RUN ./gradlew --no-daemon -q :app:bootJar -x test && cp app/build/libs/app-*.jar /app.jar

# 2단계: JRE만 담은 실행 이미지. 루트가 아닌 사용자로 돈다.
FROM eclipse-temurin:17-jre-jammy
RUN useradd --system --uid 10001 app
USER app
WORKDIR /app
COPY --from=build /app.jar app.jar
# 컨테이너 메모리에 맞춰 힙을 잡는다. 포트는 Railway가 주는 PORT(application.yml의 server.port)
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError -Dfile.encoding=UTF-8 -Duser.timezone=UTC"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
