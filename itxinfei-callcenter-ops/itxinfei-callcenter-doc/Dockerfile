FROM eclipse-temurin:25-jre

MAINTAINER 心飞为你飞

RUN mkdir -p /smart/doc \
    && cp /usr/share/zoneinfo/Asia/Shanghai /etc/localtime \
    && echo "Asia/Shanghai" > /etc/timezone

WORKDIR /smart/doc

EXPOSE 18000

ADD ./target/itxinfei-callcenter-doc-exec.jar ./app.jar

ENTRYPOINT ["java", "-Djava.security.egd=file:/dev/./urandom", "-jar", "app.jar"]

CMD ["--spring.profiles.active=test"]