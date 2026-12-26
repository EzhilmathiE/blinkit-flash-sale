FROM eclipse-temurin:21-jre
WORKDIR /app
COPY catalog-service/catalog-service.jar app.jar
EXPOSE 8082
ENTRYPOINT ["java","-XX:MaxRAMPercentage=65.0","-jar","/app/app.jar"]