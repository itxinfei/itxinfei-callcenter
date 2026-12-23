FROM eclipse-temurin:25-jre

MAINTAINER 心飞为你飞

RUN mkdir -p /smart/resource \
    && cp /usr/share/zoneinfo/Asia/Shanghai /etc/localtime \
    && echo "Asia/Shanghai" > /etc/timezone

WORKDIR /smart/resource

ENV SW_AGENT_COLLECTOR_BACKEND_SERVICES=127.0.0.1:11800 \
    SW_AGENT_NAME=itxinfei-callcenter-resource

EXPOSE 9004

ADD ./target/itxinfei-callcenter-resource-exec.jar ./app.jar

ENTRYPOINT ["java", "-Djava.security.egd=file:/dev/./urandom", "-jar", "app.jar"]

CMD ["--spring.profiles.active=test"]