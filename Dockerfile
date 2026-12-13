FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN chmod +x mvnw
COPY src src
RUN ./mvnw -B -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system app
COPY --from=build /app/target/*.jar app.jar
COPY data/sample.osm data/sample.osm
ENV SAFEROUTE_DATA_PATH=data/sample.osm
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]