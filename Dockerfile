# syntax = docker/dockerfile:1.2

#############
### build ###
#############

FROM maven:3.9.16-amazoncorretto-25 as build

WORKDIR /app

COPY . .

# Retries help when Central (or a mirror) rate-limits; avoid -U so a warm BuildKit m2 cache is reused.
ENV MAVEN_OPTS="-Dorg.slf4j.simpleLogger.log.org.apache.maven.cli.transfer.Slf4jMavenTransferListener=WARN -Dorg.slf4j.simpleLogger.showDateTime=true -Djava.awt.headless=true -Daether.connector.http.retryHandler.count=5 -Daether.connector.http.retryHandler.interval=3000"
ENV MAVEN_CLI_OPTS="-B --batch-mode --errors --fail-at-end --show-version -DinstallAtEnd=true -s /app/docker/maven-settings.xml"

RUN --mount=type=cache,target=/root/.m2/repository \
	find /root/.m2/repository -name '*.lastUpdated' -delete 2>/dev/null || true; \
	mvn $MAVEN_CLI_OPTS clean install -Dmaven.test.skip=true -DskipTests

############
### prod ###
############

FROM eclipse-temurin:25-jre
RUN apt-get update \
	&& apt-get install -y --no-install-recommends curl \
	&& rm -rf /var/lib/apt/lists/*
WORKDIR /app
EXPOSE 8080
COPY --from=build /app/epub-generator/target/epub-generator-exec.jar /app/epub-generator.jar

CMD ["java", "-jar", "epub-generator.jar"]
