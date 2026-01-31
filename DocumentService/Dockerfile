FROM gradle:7.6.1-jdk17-alpine AS build
WORKDIR /app
COPY . .
RUN gradle clean bootJar --no-daemon

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

RUN apk add --no-cache curl

RUN addgroup -S spring && \
    adduser -S spring -G spring

RUN mkdir -p /app/logs && \
    chown -R spring:spring /app && \
    chmod 755 /app/logs

COPY --from=build /app/build/libs/*.jar app.jar
RUN chown spring:spring app.jar

USER spring

HEALTHCHECK --interval=30s --timeout=3s --start-period=60s --retries=3 \
    CMD curl -f http://localhost:8080/actuator/health || exit 1

EXPOSE 8080

ENV JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -XX:+UseG1GC -Xlog:gc*:file=/app/logs/gc.log:time:filecount=5,filesize=10m"

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/app.jar"]