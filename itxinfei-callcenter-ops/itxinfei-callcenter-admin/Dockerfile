FROM eclipse-temurin:25-jre

MAINTAINER 心飞为你飞

RUN mkdir -p /smart/admin \
    && cp /usr/share/zoneinfo/Asia/Shanghai /etc/localtime \
    && echo "Asia/Shanghai" > /etc/timezone

WORKDIR /smart/admin

EXPOSE 8868

ADD ./target/itxinfei-callcenter-admin-exec.jar ./app.jar

ENTRYPOINT ["java", "-Djava.security.egd=file:/dev/./urandom", "-jar", "app.jar"]

CMD ["--spring.profiles.active=test"]