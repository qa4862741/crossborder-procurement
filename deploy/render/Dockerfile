# Render Blueprint Dockerfile.
# Render's default build context is the repository root, so every COPY below is
# relative to the repo root (the Maven project lives in backend/). This mirrors
# backend/Dockerfile, which stays the build-context-is-backend variant used by
# docker-compose.yml and manual docker builds.
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY backend/pom.xml ./pom.xml
COPY backend/src ./src
RUN mvn -B -q -Dmaven.test.skip=true package

FROM eclipse-temurin:17-jre
WORKDIR /app
ENV TZ=UTC \
    JAVA_OPTS="-XX:MaxRAMPercentage=70 -XX:+UseSerialGC"
RUN useradd -r -u 10001 app && mkdir -p /app/storage && chown -R app:app /app
COPY --from=build /build/target/procurement-backend.jar /app/app.jar
USER app
EXPOSE 8080
# 512 MB Render free instance: SerialGC + 70% max heap keeps the JVM well below
# the limit; JAVA_OPTS can be overridden from the Render dashboard if needed.
ENTRYPOINT ["sh", "-c", "exec java ${JAVA_OPTS:--XX:MaxRAMPercentage=70 -XX:+UseSerialGC} -Dfile.encoding=UTF-8 -Djava.security.egd=file:/dev/./urandom -jar /app/app.jar"]
