FROM eclipse-temurin:26-jdk AS build
WORKDIR /app

COPY fuelbridge-iam-service/.mvn/ fuelbridge-iam-service/.mvn/
COPY fuelbridge-iam-service/mvnw fuelbridge-iam-service/mvnw
RUN sed -i 's/\r$//' fuelbridge-iam-service/mvnw && chmod +x fuelbridge-iam-service/mvnw

# shared-kernel no esta publicado en un repo remoto, hay que instalarlo local antes de compilar el servicio
COPY fuelbridge-shared-kernel/pom.xml fuelbridge-shared-kernel/pom.xml
COPY fuelbridge-shared-kernel/src fuelbridge-shared-kernel/src
RUN ./fuelbridge-iam-service/mvnw -B -f fuelbridge-shared-kernel/pom.xml clean install -DskipTests

COPY fuelbridge-iam-service/pom.xml fuelbridge-iam-service/pom.xml
COPY fuelbridge-iam-service/src fuelbridge-iam-service/src
RUN ./fuelbridge-iam-service/mvnw -B -f fuelbridge-iam-service/pom.xml clean package -DskipTests

FROM eclipse-temurin:26-jre
WORKDIR /app
COPY --from=build /app/fuelbridge-iam-service/target/*.jar app.jar

EXPOSE 8089
ENTRYPOINT ["java", "-jar", "app.jar"]
