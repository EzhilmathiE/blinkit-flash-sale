FROM eclipse-temurin:21-jre
WORKDIR /app
COPY target/notification-worker-0.1.0.jar app.jar
EXPOSE 8084
ENTRYPOINT ["java","-XX:MaxRAMPercentage=75.0","-jar","/app/app.jar"]