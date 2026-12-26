# Build context: ./backend (used by docker-compose.yml and local docker builds).
# Render Blueprint builds from the repository root with deploy/render/Dockerfile.
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
COPY src ./src
RUN mvn -B -q -Dmaven.test.skip=true package

FROM eclipse-temurin:17-jre
WORKDIR /app
ENV TZ=UTC \
    JAVA_OPTS="-XX:MaxRAMPercentage=70 -XX:+UseSerialGC"
RUN useradd -r -u 10001 app && mkdir -p /app/storage && chown -R app:app /app
COPY --from=build /build/target/procurement-backend.jar /app/app.jar
USER app
EXPOSE 8080
# JAVA_OPTS is honoured at runtime, e.g. Render free (512 MB) can leave the
# default or override it from the dashboard; files in /app/storage are ephemeral
# on Render, which is why the postgres profile stores attachments in PostgreSQL.
ENTRYPOINT ["sh", "-c", "exec java ${JAVA_OPTS:--XX:MaxRAMPercentage=70 -XX:+UseSerialGC} -Dfile.encoding=UTF-8 -Djava.security.egd=file:/dev/./urandom -jar /app/app.jar"]
