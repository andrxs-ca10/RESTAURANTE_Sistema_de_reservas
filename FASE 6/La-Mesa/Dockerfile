# syntax=docker/dockerfile:1
FROM eclipse-temurin:25-jdk-noble@sha256:847485bed395e7159821278f62e75615f5ecb3b963d81f39c0cb768af7d96215 AS build
# El checksum del Wrapper corresponde al ZIP; sin unzip cambiaría a tar.gz.
RUN apt-get update \
    && apt-get install -y --no-install-recommends unzip \
    && rm -rf /var/lib/apt/lists/*
WORKDIR /build
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
COPY src/ src/
# Normalizar solo la copia Linux; los archivos de Windows permanecen intactos.
# Las pruebas con MySQL se ejecutan por separado mediante scripts/probar.ps1.
RUN --mount=type=cache,target=/root/.m2 \
    sed -i 's/\r$//' mvnw .mvn/wrapper/maven-wrapper.properties \
    && chmod 0755 mvnw \
    && ./mvnw -B -ntp -Dmaven.test.skip=true package

FROM eclipse-temurin:25-jre-noble@sha256:04c0a4b8142d7076cdf29a1620086935887ecb45568a24fb881234863a94ef7a AS runtime
RUN groupadd --system --gid 10001 lamesa \
    && useradd --system --uid 10001 --gid 10001 --no-create-home --shell /usr/sbin/nologin lamesa \
    && mkdir -p /app/.local-mail \
    && chown -R 10001:10001 /app
WORKDIR /app
COPY --from=build --chown=10001:10001 /build/target/la-mesa-0.1.0-SNAPSHOT.jar /app/app.jar
USER 10001:10001
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=5s --start-period=45s --retries=6 \
    CMD bash -ec 'exec 3<>/dev/tcp/127.0.0.1/8080; printf "GET /estado/listo HTTP/1.0\r\nHost: localhost\r\n\r\n" >&3; IFS= read -r status <&3; [[ "$status" == *" 200 "* ]]'
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
