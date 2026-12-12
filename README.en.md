# Xinfei Call Center (itxinfei-callcenter)

[中文](README.md) · English

An open-source AI call center on an Asterisk 22 kernel: a call comes in, goes to an AI agent or a human agent, is billed and is kept inside its tenant — all in one project that compiles, packages and can keep evolving.

Backend, admin console, SQL, deployment scripts, load-test tools and acceptance documents live in the same repository: **17 Maven modules, 110 API routes, 13 real pages, 21 multi-tenant isolation assertions**.

## What makes it different

- **Asterisk 22 LTS end to end** — PJSIP signalling, AGI control, AudioSocket media, AMI events; inbound, outbound, queueing, recording and CDR all happen in the PBX rather than being simulated in the application.
- **AI and human agents share one leg** — same trunk, same routing, same recording, same CDR. Escalating from AI to human swaps the answering party, not the system.
- **Tenant isolation down to physical resources** — queues, extensions, trunks and DIDs are namespaced per tenant; cross-tenant writes return 401, suspended tenants 403, scoped tokens are audited. 21 isolation assertions pass.
- **One repo, one package** — `build.ps1` builds backend and frontend together, `package.ps1` produces `release/itxinfei-callcenter-*.zip`; a frontend type error stops the build.
- **Measured capacity** — on one 16 vCPU machine, 200 concurrent AI calls at 20 cps: SIPp 200/200 completed, 0 media failures, 0 session errors; 300 calls exposes the real knee.

## Tech stack

JDK 25, Spring Boot 4.0.10, MyBatis-Flex 1.11.8, Asterisk 22 LTS, Vue 3.5, Vite 8, Ant Design Vue 4

## Docs

Architecture, agent onboarding, the eight integration methods, quick start and roadmap are in the [Chinese README](README.md).

## License

Apache License 2.0 — see [LICENSE](LICENSE).
## Contact

Questions, bug reports, cooperation and commercial licensing — reach me directly:

- Email: [itxinfei@gmail.com](mailto:itxinfei@gmail.com)
- QQ: 747011882 · QQ group: [661543188](https://qm.qq.com/cgi-bin/qm/qr?k=gNgch-wCkfUu-QbI7DZSudrax2BN7vY0)
- WeChat official account: 心飞为你飞 · scan to follow
  <img src="wechat-qr.jpg" alt="Xinfei WeChat official account QR code" width="160">
- Gitee: [gitee.com/itxinfei](https://gitee.com/itxinfei) · GitHub: [github.com/itxinfei](https://github.com/itxinfei)