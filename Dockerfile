FROM pocimg-base-java:17-jre-curl

WORKDIR /app
COPY target/gx-api-account-1.0.0.jar app.jar

EXPOSE 8081

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
