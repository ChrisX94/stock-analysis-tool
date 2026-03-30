FROM eclipse-temurin:17-jdk-alpine
WORKDIR /app
# 假設你的 jar 檔名是 twstock-0.0.1-SNAPSHOT.jar
COPY target/*.jar app.jar
EXPOSE 8087
ENTRYPOINT ["java", "-jar", "app.jar"]