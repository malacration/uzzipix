FROM eclipse-temurin:25-jdk AS build

WORKDIR /workspace/app

COPY gradlew gradlew.bat build.gradle.kts settings.gradle.kts ./
COPY gradle ./gradle

RUN chmod +x gradlew

COPY src ./src

RUN ./gradlew --no-daemon bootJar
RUN find build/libs -name '*-plain.jar' -delete
# Spring Boot 4 removeu o jarmode layertools; o equivalente e "tools extract --layers --launcher".
RUN java -Djarmode=tools -jar build/libs/*.jar extract --layers --launcher --destination build/extracted

FROM eclipse-temurin:25-jre

WORKDIR /app

COPY --from=build /workspace/app/build/extracted/dependencies/ ./
COPY --from=build /workspace/app/build/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/app/build/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/app/build/extracted/application/ ./

ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
