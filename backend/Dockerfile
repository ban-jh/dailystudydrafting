# api 이미지. 빌드 컨텍스트: backend/
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src src
RUN mvn -B -q package -DskipTests

FROM eclipse-temurin:17-jre
ENV TZ=Asia/Seoul
WORKDIR /app
RUN useradd --system --uid 1001 app && mkdir -p /app/data/uploads && chown -R app /app/data
COPY --from=build /src/target/dailystudy-api.jar app.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
