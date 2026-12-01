# 项目经营管理系统

内部项目经营管理与月度核算系统。详细设计见 [DESIGN.md](./DESIGN.md)，领域语言见 [GLOSSARY.md](./GLOSSARY.md)，关键决策见 [docs/adr](./docs/adr/)。

## 当前实施阶段

阶段一已完成：

- Vue 3 + TypeScript 前端骨架；
- Java + Spring Boot 后端；
- PostgreSQL + Flyway 基线；
- 登录、服务端会话、CSRF、登录失败锁定和首次改密；
- 部门、用户、主部门与业务角色授权；
- 基础审计记录和请求 ID；
- Docker Compose 部署。

项目、合同、经营流水和核算模块尚未实现。

已验证：

- 后端 6 个集成测试通过；
- 前端权限导航测试通过；
- 前端 TypeScript 检查和生产构建通过；
- PostgreSQL 17 + Flyway 在 Docker Compose 中完成初始化；
- 通过 Nginx 入口实际完成 CSRF、登录和首次改密门控验证。

## 启动

复制环境变量：

```powershell
Copy-Item .env.example .env
```

修改 `.env` 中的数据库与初始管理员密码，然后运行：

```powershell
docker compose up --build
```

打开 `http://localhost:8088`，使用 `.env` 中的 `APP_BOOTSTRAP_ADMIN_USERNAME` 和 `APP_BOOTSTRAP_ADMIN_PASSWORD` 登录。首次登录必须修改密码。

## 本机开发

前端需要 Node.js 24+：

```powershell
cd frontend
npm install
npm run dev
```

本机没有 JDK 21 和 Maven 时，后端验证可使用 Docker：

```powershell
docker run --rm -v "${PWD}/backend:/workspace" -w /workspace maven:3.9-eclipse-temurin-21 mvn test
```

前端验证：

```powershell
cd frontend
npm test
npm run typecheck
npm run build
```

完整联调建议使用 Docker Compose。
