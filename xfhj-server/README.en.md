# xfhj-server · Call Center Backend

Complete Spring Boot backend for the xfhj call center. It was consolidated from [SmartCall](https://gitee.com/gdzWork/SmartCall), which provides the Asterisk AI voice core and the jpower base, and now lives in the same repository as `xfhj-admin-web`.

There is no external source checkout and no patch-overlay step. All Maven modules build from this directory.

## Modules

| Directory | Responsibility |
| --- | --- |
| `xfhj-boot` | Single-process launcher; produces the executable JAR |
| `xfhj-aster` | Asterisk core and call-center business: AGI, AudioSocket, AMI, CDR, seats, queues, numbers, routes, outbound, multi-tenancy |
| `xfhj-auth` | Login, tokens, authentication |
| `xfhj-upms` | Users, roles, menus, organizations, tenants |
| `xfhj-gateway` | Service gateway |
| `xfhj-api` | Service API contracts |
| `xfhj-common` | Shared components |
| `xfhj-ops` | Operations, logging and documentation modules |
| `xfhj-maxkb` | Knowledge-base integration |
| `sql` | Base schema |
| `script` | Asterisk image and deployment assets |

Module directories, Maven artifact IDs, runtime service prefixes, the executable JAR and Java packages all use the `xfhj` namespace. The Java package was migrated from `com.qidiangk.smart` to `com.qidiangk.xfhj`, and the launcher is now `XfhjAsterStartApplication`.

## Build

```powershell
cd D:\MyCode\xfhj\xfhj-server
mvn -B -o -pl xfhj-boot -am -DskipTests package
```

Output:

```text
xfhj-server\xfhj-boot\target\xfhj-boot-exec.jar
```

Requires JDK 25 and Maven 3.9.x. The repository scripts pin JDK 25 and Maven 3.9.16.

## Run

Set the datasource and Redis settings first; see [`../docs/04-中间件版本要求.md`](../docs/04-中间件版本要求.md) for the full middleware and port matrix.

```powershell
java -jar .\xfhj-boot\target\xfhj-boot-exec.jar
```

The default HTTP port is `9999`. AGI, AudioSocket and AMI run in the same process.

Runtime service prefixes are registered from `AppConstant.JPOWER`:

```text
/xfhj-auth  /xfhj-aster  /xfhj-system  /xfhj-user  /xfhj-resource  /xfhj-log  /xfhj-maxkb
```

## Frontend

```powershell
cd D:\MyCode\xfhj\xfhj-admin-web
npm ci
npm run dev   # http://localhost:3008, /api proxied to 127.0.0.1:9999
```

## Packaging

```powershell
cd D:\MyCode\xfhj
.\scripts\build.ps1
.\scripts\package.ps1
```

`build.ps1` compiles the backend and frontend. `package.ps1` writes a deployable ZIP under `release/`, containing the executable JAR, frontend `dist`, SQL, docs and start/stop scripts.

## Compatibility notes

- Database names remain `smartaster` and `smartaster_asterisk`.
- The Java package and launcher no longer use `Smart`; only the physical database names and upstream attribution keep the original wording.
- When upgrading a running environment from the pre-rename build, clear the application Redis database once. Old Kryo cache entries contain `com.qidiangk.smart.*` class names and cannot be deserialized by the new package.
- The upstream project is credited in the repository root `README.md`.
