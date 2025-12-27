FROM eclipse-temurin:21-jdk-jammy AS build

WORKDIR /workspace
COPY . .
RUN ./gradlew -p apps/worker-media bootJar --no-daemon

FROM eclipse-temurin:21-jre-jammy

RUN apt-get update && apt-get install -y --no-install-recommends ffmpeg ca-certificates && rm -rf /var/lib/apt/lists/*

WORKDIR /app
COPY --from=build /workspace/apps/worker-media/build/libs/*.jar /app/worker-media.jar

ENV JAVA_OPTS=""
ENTRYPOINT ["bash", "-lc", "java $JAVA_OPTS -jar /app/worker-media.jar"]

