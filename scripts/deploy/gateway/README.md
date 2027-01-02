# 网关部署（宿主进程形态）

`itxinfei-callcenter-gateway` 是独立服务（`server.port=9000`，见 `src/main/resources/application-gateway.yml`）。
88 测试环境跑在宿主机、监听宿主 9000，`scripts/deploy/check-env.sh` 已把该端口列为核心检查项。
**不要**再给它单独写一套 compose 部署，避免同一服务两套口径。

## 1. 构建

```bash
mvn -o -pl itxinfei-callcenter-gateway -am package -DskipTests
# 产物：itxinfei-callcenter-gateway/target/itxinfei-callcenter-gateway.jar
```

## 2. 注入密钥（必做，否则起不来）

```bash
cp .env.example .env    # 填 ITXINFEI_CALLCENTER_JWT_SECRET
```

- `ITXINFEI_CALLCENTER_JWT_SECRET` **必填**，且必须与 boot / auth 同值——网关要解业务方签发的令牌。
  缺失时启动即失败：`缺少 JWT 签名密钥：请配置环境变量 ITXINFEI_CALLCENTER_JWT_SECRET`。
- 其余配置走 Nacos：`application-gateway.yml` 已带 `spring.config.import: optional:nacos:...`
  与 `nacos.server-addr`，不需要命令行覆盖；Nacos 密码用 `NACOS_PASSWORD`（默认空）。

## 3. 起停

```bash
set -a; . ./.env; set +a
java -Xms512m -Xmx1g -jar itxinfei-callcenter-gateway.jar
```

systemd 示例（`/etc/systemd/system/itxinfei-callcenter-gateway.service`）：

```ini
[Unit]
Description=itxinfei-callcenter gateway
After=network.target

[Service]
Type=simple
WorkingDirectory=/opt/itxinfei-callcenter/gateway
EnvironmentFile=-/opt/itxinfei-callcenter/gateway/.env
ExecStart=/usr/bin/java -Xms512m -Xmx1g -jar /opt/itxinfei-callcenter/gateway/itxinfei-callcenter-gateway.jar
Restart=on-failure
RestartSec=10

[Install]
WantedBy=multi-user.target
```

## 4. 自检

```bash
bash scripts/deploy/check-env.sh          # 含宿主 9000 端口与 Asterisk → 后端链路
ss -lnt | grep ':9000'                    # 网关在听
```

启动失败先看两条：日志里的 JWT 密钥提示（漏注入），以及 Nacos 连通性（连不上会一直重试）。

> 背景：此前仓库内没有任何网关注入载体，密钥只能靠临场环境变量（`docs/75` O-5）。本目录即补上该载体。
