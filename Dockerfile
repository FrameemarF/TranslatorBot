# Сборка бота вместе с зависимостями.
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /app
COPY . .
RUN mvn -q -DskipTests package dependency:copy-dependencies -DincludeScope=runtime

# Для запуска достаточно JRE.
FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /app/target/classes ./classes
COPY --from=build /app/target/dependency ./dependency
ENTRYPOINT ["java", "-cp", "classes:dependency/*", "org.translatorBot.Main"]
