FROM maven:3-eclipse-temurin-17 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src src
RUN mvn -q -B package -DskipTests

FROM eclipse-temurin:17-jre
# DB 볼륨이 붙는 폴더를 실행 계정 소유로 미리 만들어 둔다
RUN useradd --create-home app && mkdir /home/app/.byeolil && chown app:app /home/app/.byeolil
USER app
WORKDIR /home/app
COPY --from=build /src/target/backend-*.jar app.jar
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
