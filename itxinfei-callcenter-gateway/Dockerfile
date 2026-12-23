FROM eclipse-temurin:25-jre

MAINTAINER 心飞为你飞

RUN mkdir -p /smart/gateway \
    && cp /usr/share/zoneinfo/Asia/Shanghai /etc/localtime \
    && echo "Asia/Shanghai" > /etc/timezone

WORKDIR /smart/gateway

ENV SW_AGENT_COLLECTOR_BACKEND_SERVICES=127.0.0.1:11800 \
    SW_AGENT_NAME=itxinfei-callcenter-gateway

EXPOSE 9000

ADD ./target/itxinfei-callcenter-gateway-exec.jar ./app.jar

ENTRYPOINT ["java", "-Djava.security.egd=file:/dev/urandom", "-jar", "app.jar"]

CMD ["--spring.profiles.active=test"]