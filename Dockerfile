FROM eclipse-temurin:21-jdk AS build

WORKDIR /workspace/app

COPY gradlew gradlew.bat build.gradle.kts settings.gradle.kts ./
COPY gradle ./gradle

RUN chmod +x gradlew

COPY src ./src

RUN ./gradlew --no-daemon bootJar
RUN find build/libs -name '*-plain.jar' -delete
RUN java -Djarmode=layertools -jar build/libs/*.jar extract --destination build/extracted

FROM eclipse-temurin:21-jre

WORKDIR /app

COPY --from=build /workspace/app/build/extracted/dependencies/ ./
COPY --from=build /workspace/app/build/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/app/build/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/app/build/extracted/application/ ./

ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
