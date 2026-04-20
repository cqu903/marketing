# Acquisition Decision Service

English version: `README.md`

这是一个基于 Spring Boot + Flyway 的获客决策服务。

本文档说明如何正确配置项目，使其能够在本地正常启动和运行。

## 一、运行前需要准备什么

- Java 21 及以上
- Maven 3.9 及以上
- MySQL 8
- Node.js 20 及以上（用于 `frontend/`）
- `curl`，用于接口烟雾检查
- 可选：Docker，如果你想用容器方式启动本地 MySQL

## 二、快速启动

如果你只想最快把项目跑起来，可以按下面步骤执行：

1. 启动 MySQL，确保监听在 `127.0.0.1:3306`
2. 创建数据库 `acquisition`
3. 将 `.env.example` 复制为 `.env`
4. 如果你的 MySQL 用户名或密码不同，修改 `.env`
5. 把 `.env` 加载到当前 shell
6. 启动后端：
   ```bash
   mvn test
   mvn -q flyway:migrate
   mvn spring-boot:run
   ```
7. 在另一个终端启动前端：
   ```bash
   cd frontend
   npm install
   npm run dev -- --host 127.0.0.1 --port 8000
   ```
8. 检查后端接口：
   ```bash
   curl -s http://localhost:8080/health
   curl -s http://localhost:8080/recommendations
   curl -s http://localhost:8080/anomalies
   curl -s http://localhost:8080/reports/summary
   ```
9. 检查前端控制台：
   - 打开 `http://127.0.0.1:8000/overview`
   - 进入 `Recommendations`，点击 `Review`

## 三、数据库配置

应用通过 Spring Data JPA 和 Flyway 使用 MySQL。

### 方案 A：使用你本机已有的 MySQL

确保 MySQL 已启动，并且地址、端口与你准备写入 `.env` 的内容一致。

创建数据库：

```bash
mysql -h 127.0.0.1 -P 3306 -u root -p -e "CREATE DATABASE IF NOT EXISTS acquisition;"
```

### 方案 B：使用 Docker 启动 MySQL

```bash
docker run --name mysql \
  -e MYSQL_ROOT_PASSWORD=123321qQ \
  -p 3306:3306 \
  -d mysql:8
```

然后创建数据库：

```bash
mysql -h 127.0.0.1 -P 3306 -u root -p123321qQ -e "CREATE DATABASE IF NOT EXISTS acquisition;"
```

## 四、环境变量文件

先复制示例文件：

```bash
cp .env.example .env
```

Spring Boot 默认不会自动读取 `.env`，所以在运行 Maven 或 Spring Boot 之前，需要先加载到当前 shell：

```bash
set -a
source .env
set +a
```

## 五、必须配置的项

下面这些配置是项目能够正常启动的最小配置。

### 数据库配置

```env
ACQUISITION_DATABASE_URL=jdbc:mysql://127.0.0.1:3306/acquisition
ACQUISITION_DATABASE_USERNAME=root
ACQUISITION_DATABASE_PASSWORD=123321qQ
```

### Flyway 配置

Flyway 通过 Maven 插件直接读取 `.env`，所以这里必须和数据库配置保持一致：

```env
flyway.url=jdbc:mysql://127.0.0.1:3306/acquisition
flyway.user=root
flyway.password=123321qQ
```

如果你的本地数据库用户名或密码不同，请同时修改：

- `ACQUISITION_DATABASE_*`
- `flyway.*`

## 六、可选配置项

这些不是启动必需项，但会影响运行时行为。

### 告警阈值

```env
ACQUISITION_ALERTS_CPA_THRESHOLD=4000
ACQUISITION_ALERTS_CONVERSION_DROP_CLICKS_THRESHOLD=50
```

### 推荐 guardrail 配置

```env
ACQUISITION_RECOMMENDATIONS_CPA_CEILING=4000
ACQUISITION_RECOMMENDATIONS_DAILY_BUDGET_CAP=10000
ACQUISITION_RECOMMENDATIONS_MONTHLY_BUDGET_CAP=50000
ACQUISITION_RECOMMENDATIONS_COMPETITOR_ENABLED=false
```

### 外部数据源地址

如果你想让 connector 读取真实数据，而不是本地 fixture / 空结果，可以配置这些 URL：

```env
ACQUISITION_GOOGLE_ADS_ROWS_URL=
ACQUISITION_META_ADS_ROWS_URL=
ACQUISITION_APPLE_SEARCH_ADS_ROWS_URL=
ACQUISITION_GOOGLE_PLAY_ROWS_URL=
ACQUISITION_FUNNEL_EVENTS_ROWS_URL=
```

## 七、本地默认行为

即使你没有配置完整的外部 connector，服务也可以在本地跑通：

- Google Ads ingestion 默认读取 `classpath:fixtures/google-ads-rows.json`
- Meta、Apple Search Ads、Google Play 如果未配置 URL，会返回空数据集
- 如果 channel ingestion 后仍然没有 touchpoint，启动流程会自动回退到 sample touchpoints
- 如果 funnel events 为空，启动流程会自动写入默认 funnel snapshot

这意味着：当前 chosen V1 路径在本地不是纯 stub 模式。

## 八、完整本地运行流程

先跑质量检查：

```bash
mvn test
mvn -q -DskipTests package
```

执行 Flyway migration：

```bash
mvn -q flyway:migrate
```

启动应用：

```bash
mvn spring-boot:run
```

在另一个终端启动前端控制台：

```bash
cd frontend
npm install
npm run dev -- --host 127.0.0.1 --port 8000
```

## 九、接口烟雾检查

应用启动后，执行：

```bash
curl -s http://localhost:8080/health
curl -s http://localhost:8080/recommendations
curl -s http://localhost:8080/anomalies
curl -s http://localhost:8080/reports/summary
```

一些常用的检查接口：

- `GET /recommendations?channel=google&actionType=raise_bid&keyword=loan`
- `POST /recommendations/{recommendationId}/feedback`
- `GET /recommendations/{recommendationId}/feedback`
- `GET /anomalies?status=open&severity=high&alertType=cpa_spike`

前端烟雾检查：

```bash
cd frontend
npm test
npm run build
npm run playwright -- e2e/console-smoke.spec.ts
```

## 十、调度与启动时的 bootstrap 行为

- 调度功能在 `src/main/java/com/company/acquisition/AcquisitionDecisionApplication.java` 中启用
- 各类 cron 可在 `src/main/resources/application.yml` 中通过 `acquisition.*.cron` 配置
- 调度线程池配置位于 `spring.task.scheduling`
- 应用启动时会按顺序执行：
  1. 如果 keyword master 为空，则先写入 keyword master seed 数据
  2. 执行 channel ingestion
  3. 如果 ingestion 后仍然没有 touchpoints，则回退写入 sample touchpoints
  4. 如果 funnel events 为空，则写入默认 funnel events
  5. 构建 attribution bridge
  6. 构建 signals
  7. 生成 recommendations
  8. 检测 anomalies

## 十点一、startup skill

当前仓库还提供了一个本地启动 skill，位置在 `/.agents/skills/startup`。

可用脚本：

- 启动服务：
  ```bash
  bash .agents/skills/startup/scripts/start_project.sh
  ```
- 查看状态：
  ```bash
  bash .agents/skills/startup/scripts/status_project.sh
  ```
- 停止服务：
  ```bash
  bash .agents/skills/startup/scripts/stop_project.sh
  ```

它会执行的事情：

- 从 `.env` 中加载 `ACQUISITION_*` 变量
- 在 `frontend/` 启动前端 dev server（`127.0.0.1:8000`）
- 执行 Flyway migration
- 打包应用
- 用打出来的 jar 启动 Spring Boot 后端
- 检查 `http://127.0.0.1:8000/overview`
- 检查 `http://localhost:8080/health`
- 在启动/状态输出中区分前端归属（`managed` 或 `unmanaged`）
- stop 脚本只停止托管前端 pid；若是非托管前端仍在运行会如实报告
- 将前后端 pid / 日志写入 `.ralph/`

常用运行时文件：

- 后端日志：`.ralph/startup-backend.log`
- 前端日志：`.ralph/startup-frontend.log`
- 打包日志：`.ralph/startup-package.log`
- 后端 pid：`.ralph/startup-backend.pid`
- 前端 pid：`.ralph/startup-frontend.pid`

## 十一、常见启动问题

### 1. MySQL 连接失败

请检查：

- MySQL 是否已经启动
- `ACQUISITION_DATABASE_URL` 中的 host / port 是否正确
- 用户名密码是否正确
- `acquisition` 数据库是否已经创建

### 2. Flyway 能跑但应用启动失败

通常是因为 Spring datasource 配置和 Flyway 配置不一致。请确保下面两组配置一致：

- `ACQUISITION_DATABASE_URL`、`ACQUISITION_DATABASE_USERNAME`、`ACQUISITION_DATABASE_PASSWORD`
- `flyway.url`、`flyway.user`、`flyway.password`

### 3. 没有看到外部营销数据

这通常是正常现象，除非你显式配置了 connector URL。默认行为是：

- Google 使用内置 fixture 文件
- 其他渠道 connector 默认返回空数据

## 十二、推荐的本地 `.env` 示例

```env
ACQUISITION_DATABASE_URL=jdbc:mysql://127.0.0.1:3306/acquisition
ACQUISITION_DATABASE_USERNAME=root
ACQUISITION_DATABASE_PASSWORD=123321qQ

ACQUISITION_ALERTS_CPA_THRESHOLD=4000
ACQUISITION_ALERTS_CONVERSION_DROP_CLICKS_THRESHOLD=50

ACQUISITION_RECOMMENDATIONS_CPA_CEILING=4000
ACQUISITION_RECOMMENDATIONS_DAILY_BUDGET_CAP=10000
ACQUISITION_RECOMMENDATIONS_MONTHLY_BUDGET_CAP=50000
ACQUISITION_RECOMMENDATIONS_COMPETITOR_ENABLED=false

ACQUISITION_GOOGLE_ADS_ROWS_URL=
ACQUISITION_META_ADS_ROWS_URL=
ACQUISITION_APPLE_SEARCH_ADS_ROWS_URL=
ACQUISITION_GOOGLE_PLAY_ROWS_URL=
ACQUISITION_FUNNEL_EVENTS_ROWS_URL=

flyway.url=jdbc:mysql://127.0.0.1:3306/acquisition
flyway.user=root
flyway.password=123321qQ
```
