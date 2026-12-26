FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

COPY pom.xml ./pom.xml
COPY common ./common
COPY inventory-service/pom.xml ./inventory-service/pom.xml
COPY checkout-service/pom.xml ./checkout-service/pom.xml
COPY catalog-service ./catalog-service
COPY notification-worker/pom.xml ./notification-worker/pom.xml

RUN mvn -q -DskipTests -pl catalog-service -am package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /build/catalog-service/target/catalog-service-0.1.0.jar app.jar
EXPOSE 8082
ENTRYPOINT ["java","-XX:MaxRAMPercentage=65.0","-jar","/app/app.jar"]# cache-bust-2
