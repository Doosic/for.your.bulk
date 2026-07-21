FROM eclipse-temurin:21-jre
WORKDIR /app

ENV JAVA_OPTS=""
COPY bulk.jar /app/app.jar

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/app.jar"]
