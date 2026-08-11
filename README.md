# Link Duel

1v1 在线对战连连看。当前阶段使用本机 MySQL 和 Redis，Docker Compose 会在核心功能完成并验证通过后再加入。

## 目录

- `backend/`：Spring Boot 3 + Java 17+ 后端
- `frontend/`：Vue 3 + TypeScript + Vite 前端
- `PRODUCT_DESIGN.md`：产品与技术设计基线

## 本地前置条件

- Java 17 或更高版本
- Maven 3.9+（或项目 Maven Wrapper）
- Node.js 20+、npm 10+
- MySQL 8+
- Redis 6+

请先创建数据库（只需要创建数据库，不需要手工建表）：

```sql
CREATE DATABASE link_duel CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

复制 `.env.example` 为 `.env`，按本机 MySQL 和 Redis 配置修改。Spring Boot 默认读取 `local` profile；Flyway 会在启动时自动建表，应用首次启动会自动写入两个测试账号：

```text
player_a@example.com / Test123456!
player_b@example.com / Test123456!
```

## 启动后端

在 `backend/` 目录执行：

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

Windows 如果 Maven 未加入 PATH，可使用本机 Maven 安装目录：

```powershell
$env:JAVA_HOME = "D:\java\jdk"
& "D:\maven\apache-maven-3.9.7\bin\mvn.cmd" spring-boot:run -Dspring-boot.run.profiles=local
```

健康检查：`GET http://localhost:8080/api/health`

## 启动前端

在 `frontend/` 目录执行：

```bash
npm install
npm run dev
```

默认地址：`http://localhost:5173`

完整的双账号运行与验收步骤见 `RUNBOOK.md`，也可以直接使用 `scripts/start-backend.ps1` 和 `scripts/start-frontend.ps1`。

## 当前实现阶段

目前已完成 Redis 会话登录、匹配队列、双人房间、WebSocket 鉴权与重连、固定 6×6 成对棋盘、双方独立棋盘状态、可解棋盘生成与死局自动重排、最多两次转弯路径校验、服务端消除、实时双方进度、幂等请求、MySQL 结算和 Redis 排行榜。本地运行与浏览器验收方式见 `RUNBOOK.md`。

## 约束

后续开发遵守 `PRODUCT_DESIGN.md`：服务端是游戏规则和结算的唯一权威；Redis 保存实时/未结束状态；MySQL 保存最终数据；Docker Compose 最后适配。
