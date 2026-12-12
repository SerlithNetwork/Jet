# syntax=docker/dockerfile:1

# ---- Build ----
# Runs on the builder's own architecture: the jar is identical for every target
# platform, so multi-arch images compile once instead of once per platform.
FROM --platform=$BUILDPLATFORM eclipse-temurin:21-jdk AS build
WORKDIR /src

COPY gradlew settings.gradle.kts build.gradle.kts gradle.properties ./
COPY gradle ./gradle

# Download Gradle and every dependency into its own cached layer
COPY <<'EOF' /tmp/resolve.init.gradle.kts
allprojects {
    tasks.register("resolveAll") {
        doLast {
            configurations.filter { it.isCanBeResolved }.forEach { runCatching { it.resolve() } }
        }
    }
}
EOF
RUN sh ./gradlew --no-daemon -q -I /tmp/resolve.init.gradle.kts resolveAll

COPY src ./src
RUN sh ./gradlew --no-daemon --offline bootJar

# Split the jar into layers (dependencies / application) so a code change only
# replaces the small application layer of the final image
RUN java -Djarmode=tools -jar build/libs/*.jar extract --layers --destination /extracted \
    && mv /extracted/application/*.jar /extracted/application/jet.jar

# ---- Runtime ----
# Referenced from gh.com/lucko/bytebin
FROM eclipse-temurin:25-jre-alpine

RUN addgroup -S jet && adduser -S -G jet jet \
    && mkdir -p /opt/jet/pictures /opt/jet/config \
    && chown -R jet:jet /opt/jet
USER jet
WORKDIR /opt/jet

COPY --from=build --chown=jet:jet /extracted/dependencies/ ./
COPY --from=build --chown=jet:jet /extracted/spring-boot-loader/ ./
COPY --from=build --chown=jet:jet /extracted/snapshot-dependencies/ ./
COPY --from=build --chown=jet:jet /extracted/application/ ./

VOLUME ["/opt/jet/pictures", "/opt/jet/config"]

HEALTHCHECK --interval=1m --timeout=5s \
    CMD wget http://localhost:9420/v1/health -q -O - | grep -c '{"status":"ok"}' || exit 1

EXPOSE 9420/tcp
CMD ["java", "-jar", "jet.jar"]
