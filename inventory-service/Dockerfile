FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

COPY pom.xml ./pom.xml
COPY common ./common
COPY inventory-service ./inventory-service
COPY checkout-service/pom.xml ./checkout-service/pom.xml
COPY catalog-service/pom.xml ./catalog-service/pom.xml
COPY notification-worker/pom.xml ./notification-worker/pom.xml

RUN mvn -q -DskipTests -pl inventory-service -am package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /build/inventory-service/target/inventory-service-0.1.0.jar app.jar
EXPOSE 8081
ENTRYPOINT ["java","-XX:MaxRAMPercentage=75.0","-jar","/app/app.jar"]