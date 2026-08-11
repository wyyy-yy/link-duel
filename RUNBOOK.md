# Link Duel 本地运行与验收手册

## 1. 启动前检查

确认以下服务正在运行：

- MySQL 8：`localhost:3306`
- Redis：`localhost:6379`
- JDK 17：`D:\java\jdk`
- Maven：`D:\maven\apache-maven-3.9.7`
- Node.js 20+

项目根目录的 `.env` 已用于本地连接配置，且被 `.gitignore` 忽略。

## 2. 启动后端

打开第一个 PowerShell：

```powershell
cd D:\123\qqq
.\scripts\start-backend.ps1
```

看到 `Started LinkDuelApplication` 后，访问：

```text
http://localhost:8080/api/health
```

应返回 `status: UP`。

## 3. 启动前端

打开第二个普通 PowerShell（不要在受限沙箱终端内安装依赖）：

```powershell
cd D:\123\qqq
.\scripts\start-frontend.ps1
```

首次运行会执行 `npm install`。启动成功后访问：

```text
http://localhost:5173
```

## 4. 双账号验收

分别使用普通窗口和无痕窗口打开前端。

账号 A：

```text
player_a@example.com
Test123456!
```

账号 B：

```text
player_b@example.com
Test123456!
```

依次检查：

1. 两个账号均能登录。
2. A 点击 `Start matchmaking` 后显示匹配中。
3. B 点击 `Start matchmaking` 后，双方进入同一个房间。
4. 双方棋盘初始布局一致。
5. 点击任意相邻的两个相同图案，当前玩家棋盘消除两个格子。
6. 对方页面看到对应格子闪烁、进度和分数更新。
7. 在对局页面刷新浏览器，登录会话、房间和棋盘状态可以恢复。
8. 短暂关闭网络或后端时，页面显示断开；恢复后 WebSocket 自动重试。
9. 任一玩家清空 18 对图案后显示结果。
10. 返回大厅后排行榜积分更新：胜者 `+10`，败者 `-5`，最低为 0。
11. 完成的对局在 MySQL `matches` 表中只有一条结算记录，`settlement_version = 1`。

## 5. 自动测试

```powershell
cd D:\123\qqq
$env:JAVA_HOME = 'D:\java\jdk'
& 'D:\maven\apache-maven-3.9.7\bin\mvn.cmd' -f backend\pom.xml test
```

期望结果：`BUILD SUCCESS`。

## 6. 当前部署约束

当前只使用本机 MySQL 和 Redis。Docker Compose 尚未加入启动流程，需等待本地手工验收通过后再进行最终打包。

