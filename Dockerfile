FROM pocimg-base-java:17-jre-curl

WORKDIR /app

COPY target/gx-api-account-1.0.0.jar /app/gx-api-account.jar

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/gx-api-account.jar"]
