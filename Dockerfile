FROM eclipse-temurin:21-jdk-alpine AS builder
WORKDIR /build
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN ./mvnw -q -B dependency:go-offline
COPY src src
RUN ./mvnw -q -B package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=builder /build/target/pastejava-*.jar app.jar
RUN mkdir -p data
VOLUME ["/app/data"]
EXPOSE 8080
ENV DATA_DIR=/app/data
CMD ["java", "-jar", "app.jar"]
