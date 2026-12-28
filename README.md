# 任务管理 API v1.0

> 第 5 周收尾发布版：把 6 周学习代码整理成一个**可初始化、可运行、可测试、可演示**的任务管理 REST API。
>
> 项目由 4 张表（`project` / `task` / `task_comment` / `task_status_log`）、19 个业务接口 + 1 个健康检查接口、13 个测试类共 81 个自动化用例组成。

## 一、第 5 周交付清单

| 清单要求 | 本仓库对应内容 |
|---|---|
| 任务管理 API v1.0 | 全部 19 个业务接口 + 健康检查，版本号 `1.0.0`（`pom.xml` / `app.version` / `/api/health`） |
| `init.sql` | 根目录 [`init.sql`](init.sql)：重置 `task_api` / `task_api_test` 两个库，表由应用启动时 Flyway 自动创建（V1 → V2 → V3） |
| OpenAPI 文档 | 运行时 Swagger UI：`/swagger-ui.html`；静态导出：[`docs/openapi.json`](docs/openapi.json)（OpenAPI 3.1.0，标题「任务管理 API」，version 1.0.0） |
| API 集合 | [`docs/task-api.postman_collection.json`](docs/task-api.postman_collection.json)（Postman v2.1，21 个请求，创建资源后自动回填 id 变量） |
| ≥15 个自动化测试 | **13 个测试类、81 个用例**，全部通过；覆盖正常、参数错误、数据不存在、事务回滚四类场景（见第四节） |
| README | 本文件（启动步骤、数据库初始化、接口地址、项目结构、测试矩阵） |
| Skill 使用记录 | [`docs/skill-review.md`](docs/skill-review.md)：用 `java-code-review-report` Skill 审查 → 人工筛选 → 修复 → 回归测试 |
| 演示记录 + Git 标签 | [`docs/demo.md`](docs/demo.md)；Git 标签 `v1.0.0` |
| 验收标准 | 已安装 JDK 17+ 与 MySQL 8 的机器，按本文「快速开始」约 5 分钟（＜15 分钟）即可初始化并启动 |

## 二、功能与技术栈

- **三个业务模块**：项目 8 个接口、任务 7 个接口、评论 4 个接口，另有健康检查 1 个。
- **关联查询**：`GET /api/comments` 走 `task_comment JOIN task JOIN project` 三表 JOIN（`resources/mapper/CommentMapper.xml`），可按关键字/任务/项目筛选并分页；`GET /api/projects/{id}/summary` 跨表统计任务数与评论数。
- **状态机**：任务状态只允许 `TODO → DOING`、`DOING → TODO/DONE`、`DONE → DOING`；规则只在 `common/TaskStatus.java`，非法流转返回 409 / `code=40902` 且不写日志；每次合法流转写 `task_status_log`。
- **事务**：状态更新 + 写日志同一事务（中途失败自动回滚）；删除任务/项目级联删除评论与日志同一事务；V3 外键 `ON DELETE CASCADE` 再兜底。
- **统一响应与异常**：成功/失败统一 `ApiResponse{code,message,data,timestamp}`；`ErrorCode` 5 位码（3 位 HTTP + 2 位序号）；`@RestControllerAdvice` 统一处理 11 类异常。

| 组件 | 版本 | 说明 |
|---|---|---|
| JDK | 17+ | 编译目标 17，本机 JDK 25 实测通过 |
| Spring Boot | 3.5.16 | Web / Validation / Actuator / Test |
| MyBatis-Plus | 3.5.19 | 含 `mybatis-plus-jsqlparser`（分页插件必需） |
| MySQL | 8.0+ | 字符集 utf8mb4，排序规则 utf8mb4_0900_ai_ci |
| Flyway | 随 Boot 管理 | `flyway-core` + `flyway-mysql`，迁移脚本 `db/migration/V1~V3` |
| springdoc-openapi | 2.8.17 | Swagger UI `/swagger-ui.html`、`/v3/api-docs` |
| Maven | 3.6+ | `mvn clean package` 自动跑 81 个测试 |

## 三、快速开始（约 5 分钟，＜15 分钟验收线）

### 0. 环境要求

- JDK 17 或更高（`java -version` 有输出）
- MySQL 8 已启动在本机 3306（`localhost` 或 `127.0.0.1`）
- Maven 3.6+（仓库已配好即可；也可直接用 IDE 的 Maven 面板）

### 1. 初始化数据库（清空重建两个空库）

在项目根目录执行（会提示输入本机 root 口令）：

```bash
mysql -uroot -p < init.sql
```

也可以在 VS Code 的数据库插件里打开 `init.sql` 直接执行。执行后只创建两个**空库**：

- `task_api`：开发/演示库
- `task_api_test`：自动化测试库（测试不会碰开发库）

> 表结构不在这里手工建：应用启动时 Flyway 按版本顺序执行 `V1 → V2 → V3` 自动建 4 张业务表 + `flyway_schema_history` 记账表 + 3 条外键。

### 2. 构建并运行测试（可选但推荐）

```bash
mvn clean package
```

- 自动运行 **81 个测试**，结果应为 `Tests run: 81, Failures: 0, Errors: 0, Skipped: 0`
- 产出 `target/task-api-1.0.0.jar`

只想跑测试不打包：`mvn test`。

### 3. 启动应用

```bash
java -jar target/task-api-1.0.0.jar
```

- 默认端口 **8080**；启动日志中可见 `Successfully applied 3 migrations`，说明建表完成
- 想看真实 SQL 日志（开发调试）：`java -jar target/task-api-1.0.0.jar --spring.profiles.active=dev`
- 端口被占用时临时换端口：`java -jar target/task-api-1.0.0.jar --server.port=8081`

在 VS Code 里也可以直接 Run `TaskApiApplication`（等同默认配置）。

### 4. 验证启动成功

浏览器或 curl 任选：

```bash
curl http://127.0.0.1:8080/api/health
# {"status":"UP","version":"1.0.0","app":"task-api"}

curl http://127.0.0.1:8080/actuator/health
# {"status":"UP"}
```

- **Swagger 调试页**：<http://127.0.0.1:8080/swagger-ui.html>
- **OpenAPI JSON**：<http://127.0.0.1:8080/v3/api-docs>（静态导出在 `docs/openapi.json`）

### 5. 一键冒烟（30 项断言）

保持应用运行，另开一个终端：

```bash
bash scripts/check-api.sh
# 总计：30 通过 / 0 失败
```

如果换过端口：`BASE_URL=http://127.0.0.1:8081/api bash scripts/check-api.sh`。

脚本覆盖：健康检查与版本号 → 项目创建/重名 409 → 任务分页 → 评论新增/参数错误/不存在 → 三表 JOIN → 项目概览 → 状态机合法与非法流转 → 事务回滚 → 级联删除 → 文档地址。跑完会自动清理它创建的演示项目。

### 6. 导入 API 集合（Postman）

1. 打开 Postman → **Import** → 选择 `docs/task-api.postman_collection.json`
2. 确认集合变量 `baseUrl = http://127.0.0.1:8080`
3. 按分组顺序执行：**项目管理 → 任务管理 → 评论管理**
4. 新建项目/任务/评论的请求带有 Tests 脚本，会自动把返回 id 写入变量 `projectId` / `taskId` / `commentId`

## 四、配置说明

主配置：`src/main/resources/application.yml`；开发 profile：`src/main/resources/application-dev.yml`；测试配置：`src/test/resources/application.yml`。

| 配置项 | 默认值 | 说明 |
|---|---|---|
| `server.port` | `8080` | 可通过 `--server.port=` 覆盖 |
| `spring.datasource.url` | 本机 `task_api` 库，带 `createDatabaseIfNotExist=true` | 环境变量 `DB_URL` 可整体覆盖 |
| `spring.datasource.username` | `root`（教学默认） | 环境变量 `DB_USER` 覆盖 |
| `spring.datasource.password` | 本地教学默认值 | 环境变量 `DB_PASSWORD` 覆盖；**生产/共享环境必须覆盖，不要把真实口令提交到仓库** |
| `app.version` | `1.0.0` | `/api/health` 与 OpenAPI 文档版本 |
| `mybatis-plus.configuration.log-impl` | `NoLoggingImpl` | 默认不打 SQL 日志；`--spring.profiles.active=dev` 时切换为 `StdOutImpl` |
| `spring.jackson.deserialization.fail-on-unknown-properties` | `true` | 请求体出现 DTO 未定义字段（如 PUT 传 `status`）直接 400 |
| `springdoc.swagger-ui.enabled` | `true` | 生产环境可设 `false` 关闭文档页 |

> 安全提示：仓库里的数据库账号口令默认值仅用于**本地教学库**；任何共享/生产环境请用环境变量 `DB_USER` / `DB_PASSWORD` / `DB_URL` 覆盖，并关闭 Swagger 与 dev profile。

## 五、接口地址与清单

统一前缀：`http://127.0.0.1:8080`；成功返回 `code=0`，失败同时返回对应 HTTP 状态码与 5 位业务码。

### 1. 项目管理（8 个）

| # | 方法与路径 | 说明 |
|---|---|---|
| 1 | `POST /api/projects` | 新增项目（名称唯一，重名 409） |
| 2 | `POST /api/projects/with-first-task` | **事务**：创建项目 + 首个任务（首任务标题为空时项目一并回滚） |
| 3 | `GET /api/projects?page=&size=&keyword=` | 分页 + 名称关键字（`%`/`_` 按字面量转义） |
| 4 | `GET /api/projects/{id}` | 项目详情 |
| 5 | `GET /api/projects/{id}/summary` | 项目概览：任务数 + 评论数（跨表统计） |
| 6 | `GET /api/projects/{id}/tasks?page=&size=&status=` | 项目下任务分页，可按状态筛选 |
| 7 | `PUT /api/projects/{id}` | 修改名称/描述（局部更新） |
| 8 | `DELETE /api/projects/{id}` | 删除项目并级联删除任务/评论/日志（事务） |

### 2. 任务管理（7 个）

| # | 方法与路径 | 说明 |
|---|---|---|
| 9 | `POST /api/tasks` | 新增任务，状态默认 `TODO` |
| 10 | `GET /api/tasks?page=&size=&status=&projectId=&keyword=` | 分页 + 条件查询（状态/项目/标题关键字） |
| 11 | `GET /api/tasks/{id}` | 任务详情 |
| 12 | `PUT /api/tasks/{id}` | 修改标题/描述（**不接受 `status`**，传入返回 400 / `code=40002`） |
| 13 | `PATCH /api/tasks/{id}/status` | 状态流转（状态机 + 写日志 + 事务） |
| 14 | `GET /api/tasks/{id}/status-logs` | 状态流转历史（新 → 旧） |
| 15 | `DELETE /api/tasks/{id}` | 删除任务并级联删除评论/日志（事务） |

### 3. 评论管理（4 个）

| # | 方法与路径 | 说明 |
|---|---|---|
| 16 | `POST /api/tasks/{taskId}/comments` | 给任务新增评论（任务不存在 404） |
| 17 | `GET /api/tasks/{taskId}/comments?page=&size=&keyword=` | 按任务分页查评论 |
| 18 | `GET /api/comments?page=&size=&keyword=&taskId=&projectId=` | **三表 JOIN**：返回评论 + 任务标题/状态 + 项目名称 |
| 19 | `DELETE /api/comments/{id}` | 删除评论 |

### 4. 健康检查

| # | 方法与路径 | 说明 |
|---|---|---|
| 20 | `GET /api/health` | `{"status":"UP","version":"1.0.0","app":"task-api"}` |
| — | `GET /actuator/health` | Spring Boot Actuator 健康检查 |

分页参数约定：`page` 从 1 开始且 ≥1；`size` 范围 1–100（分页插件 `maxLimit=100` 兜底），越界返回 400。

## 六、统一响应与错误码

成功：

```json
{ "code": 0, "message": "ok", "data": { }, "timestamp": "2026-12-28T10:30:00" }
```

失败（示例：任务不存在）：

```json
{ "code": 40401, "message": "任务 999 不存在", "data": null, "timestamp": "2026-12-28T10:30:00" }
```

| 业务码 | HTTP | 枚举 | 含义 |
|---|---|---|---|
| `0` | 200/201/204 | `OK` | 成功 |
| `40001` | 400 | `PARAM_INVALID` | 参数校验失败（空白、超长、分页越界、非法状态值等） |
| `40002` | 400 | `REQUEST_BODY_INVALID` | 请求体格式错误或出现未知字段 |
| `40003` | 400 | `PARAM_TYPE_MISMATCH` | 路径/查询参数类型不对（如 `/api/tasks/abc`） |
| `40401` | 404 | `TASK_NOT_FOUND` | 任务不存在 |
| `40402` | 404 | `API_NOT_FOUND` | 接口路径不存在 |
| `40403` | 404 | `PROJECT_NOT_FOUND` | 项目不存在 |
| `40404` | 404 | `COMMENT_NOT_FOUND` | 评论不存在 |
| `40501` | 405 | `METHOD_NOT_ALLOWED` | 请求方法不支持 |
| `40901` | 409 | `PROJECT_NAME_DUPLICATE` | 项目名称已存在（唯一索引） |
| `40902` | 409 | `TASK_STATUS_ILLEGAL` | 状态流转不合法 / 并发状态冲突 |
| `40903` | 409 | `DATA_CONFLICT` | 数据库约束冲突（V3 外键兜底） |
| `50000` | 500 | `INTERNAL_ERROR` | 服务器内部错误（兜底，不泄露内部细节） |

## 七、状态机

规则唯一来源：`src/main/java/com/example/taskapi/common/TaskStatus.java`

```text
TODO  → DOING              （开始做）
DOING → TODO | DONE        （暂停 / 完成）
DONE  → DOING              （重新打开）
```

- 入口只有 `PATCH /api/tasks/{id}/status`；`PUT /api/tasks/{id}` 的请求体里出现 `status` 会被 Jackson 拒绝（400 / `code=40002`），无法绕过状态机。
- 每次成功流转在同一事务内写入 `task_status_log`（`from_status`、`to_status`、`note`、`operator`，`operator` 默认 `system`）。
- 条件更新 `UPDATE task SET status=? WHERE id=? AND status=旧状态`：并发下只有一个人成功，另一个人 `rows=0` 得到 409。
- 事务演示点：`note` 超过 200 字会在更新状态**之后**抛异常并回滚，状态保持原值且不写日志（见 `TaskStatusTxTest`）。

## 八、数据库与迁移（4 张表 + 3 条外键）

| 迁移脚本 | 内容 |
|---|---|
| `db/migration/V1__init_schema.sql` | 建表 `project`、`task` |
| `db/migration/V2__comment_and_status_log.sql` | 建表 `task_comment`、`task_status_log` |
| `db/migration/V3__add_foreign_keys.sql` | 清理孤儿数据 + 三条外键（`ON DELETE CASCADE`） |

- 关系：`project 1:N task 1:N task_comment`、`task 1:N task_status_log`，评论表**没有** `project_id`，按项目查评论必须 JOIN `task`。
- 完整 ER 图、字段选型、索引设计、外键说明见 [`docs/er.md`](docs/er.md)。
- 已执行过的迁移文件不能改内容（Flyway 校验和会报错），结构变更一律新增 `V4__xxx.sql`。
- 旧库升级：若库之前停在 V2，直接启动应用即自动执行 V3（先清理孤儿数据再加外键）；想从零重来就执行 `init.sql`。

## 九、测试（13 个测试类、81 个用例）

### 运行方式

- 命令行：`mvn test`（或 `mvn clean package` 自动执行）
- VS Code：左侧测试（烧瓶图标）→ Run All
- 测试库：`task_api_test`（由 `src/test/resources/application.yml` 指定），每个测试类 `@BeforeEach` 按「日志 → 评论 → 任务 → 项目」清表，不影响 `task_api` 开发库。

### 测试矩阵（对应第 5 周任务 2 的四类场景）

| 场景 | 代表测试类（用例数） | 覆盖内容 |
|---|---|---|
| 正常流程 | `ProjectApiTest`(12)、`TaskApiTest`(7)、`CommentApiTest`(11)、`CommentJoinQueryTest`(9)、`TaskPageSearchTest`(9)、`PagingApiTest`(6)、`TaskStatusFlowTest`(11)、`CascadeDeleteTest`(4) | CRUD、分页、搜索、三表 JOIN、项目概览、状态机合法流转、级联删除 |
| 参数错误 | 分布在上述测试类中（约 25 个用例） | 空白名称/标题/评论、超长字段、分页越界（`size=101`/`page=0`）、非法状态值 `FINISHED`、缺 `status`、`operator` 超长、PUT 带 `status` → 400、未知字段 → 400/40002 |
| 数据不存在 | 各模块测试类 | 项目 404/40403、任务 404/40401、评论 404/40404、接口 404/40402 |
| 事务回滚 | `TaskStatusTxTest`(4)、`ProjectTxTest`(2)、`ProjectApiTest`(2)、`CascadeDeleteTest`(4) | 状态更新 + 日志回滚、项目 + 首任务回滚、级联删除原子性 |
| v1.0 新增 | `HealthApiTest`(2)、`ForeignKeyConstraintTest`(2)、`ActuatorHealthTest`(2) | 健康检查版本、统一错误外壳、V3 外键拒绝孤儿数据、Actuator |

### 关键用例（答辩可现场指）

| 用例 | 证明什么 |
|---|---|
| `TaskStatusTxTest.changeStatus_tooLongNote_rollsBackStatus` | 事务回滚：更新后抛异常，状态回到 `TODO` |
| `TaskApiTest.update_rejectsStatusField` | PUT 传 `status` 被拒（400/40002），状态机不可绕过 |
| `CommentJoinQueryTest.join_returnsTaskAndProjectFields` | 三表 JOIN 真实返回任务标题/项目名称 |
| `CascadeDeleteTest.deleteProject_cascadesAll` | 删项目后四张表无孤儿、其他项目不受影响 |
| `ForeignKeyConstraintTest.commentWithoutTask_rejectedByDatabase` | V3 外键数据库层兜底 |
| `HealthApiTest.unknownPath_returnsUnifiedError` | 不存在接口也返回统一错误外壳（404/40402） |

### 事务反证实验（最有说服力的验收）

1. 把 `TaskService.java` 的 `changeStatus` 方法上的 `@Transactional(rollbackFor = Exception.class)` 注释掉；
2. 只运行 `TaskStatusTxTest` → 其中 2 个用例失败（`expected: "TODO" but was: "DOING"`）；
3. 恢复注解 → 4/4 通过。说明事务注解真的在起作用，而不是测试写松了。

## 十、API 文档与 API 集合

| 交付物 | 位置 / 地址 | 说明 |
|---|---|---|
| Swagger UI（在线调试） | `http://127.0.0.1:8080/swagger-ui.html` | 应用启动后可访问，按「项目管理 / 任务管理 / 评论管理 / 健康检查」分组 |
| OpenAPI JSON（运行时） | `http://127.0.0.1:8080/v3/api-docs` | OpenAPI 3.1.0，可用 codegen 生成客户端 |
| OpenAPI JSON（静态导出） | `docs/openapi.json` | 由运行时 `/v3/api-docs` 导出（title=任务管理 API，version=1.0.0，13 个 path / 20 个操作） |
| API 集合（Postman） | `docs/task-api.postman_collection.json` | 21 个请求（19 业务 + 2 健康检查），内置变量与 id 自动回填脚本 |

## 十一、演示记录与验收方式

- **演示记录**：[`docs/demo.md`](docs/demo.md) —— 按「空库初始化 → 启动 → Flyway v1/v2/v3 → 表与外键 → 健康检查 → 冒烟 30/30 → 测试 81/81」实际执行并记录。
- **一键冒烟**：`bash scripts/check-api.sh`（需应用运行中，默认 8080，可用 `BASE_URL` 覆盖）。
- **Git 标签**：`v1.0.0`（附注标签，指向 v1.0 发布提交）。

最短验收路径：

1. VS Code 测试面板 Run All → **81 passed**；
2. 打开 `docs/demo.md` 对照演示记录，按本文「快速开始」从 `init.sql` 跑到 `check-api.sh` 30/30；
3. 打开 `docs/skill-review.md` 看 Skill 审查记录，现场复跑扫描命令。

## 十二、项目结构

```text
week05/
├── README.md                     # 本文档（v1.0）
├── init.sql                      # 重置数据库（只建空库，表由 Flyway 创建）
├── pom.xml                       # 版本 1.0.0
├── scripts/
│   └── check-api.sh              # 冒烟脚本（30 项断言）
├── docs/
│   ├── demo.md                   # 演示记录（周末验收）
│   ├── er.md                     # ER 图与数据库设计（含 V3 外键）
│   ├── openapi.json              # 导出的 OpenAPI 3.1 文档
│   ├── task-api.postman_collection.json  # Postman API 集合
│   ├── skill-review.md           # Skill 使用与验证记录
│   └── code-review-sql-service.md # 第 4 周代码审查报告（历史留档）
└── src/
    ├── main/
    │   ├── java/com/example/taskapi/
    │   │   ├── common/           # ApiResponse / ErrorCode / BusinessException / GlobalExceptionHandler / TaskStatus / LikeKeyword
    │   │   ├── config/           # MyBatis-Plus 分页插件 / 自动填充 / OpenAPI 元信息
    │   │   ├── controller/       # ProjectController / TaskController / CommentController / HealthController
    │   │   ├── dto/              # 请求与响应 record、PageResult、校验分组
    │   │   ├── mapper/           # 4 个 Mapper（CommentMapper 含 JOIN 与跨表 COUNT）
    │   │   ├── model/            # 4 个实体
    │   │   ├── service/          # ProjectService / TaskService / CommentService
    │   │   └── validation/       # @ValidTaskStatus + 校验器
    │   └── resources/
    │       ├── application.yml         # 主配置（默认关闭 SQL 日志）
    │       ├── application-dev.yml     # 开发 profile（打开 SQL 日志）
    │       ├── db/migration/           # Flyway V1 / V2 / V3
    │       └── mapper/CommentMapper.xml # 三表 JOIN SQL
    └── test/
        ├── resources/application.yml   # 测试库 task_api_test
        └── java/com/example/taskapi/   # 13 个测试类、81 个用例
```

## 十三、常见问题（FAQ）

| 问题 | 原因与处理 |
|---|---|
| 启动报 `Port 8080 was already in use` | 已有实例在运行；停掉它，或 `--server.port=8081` 换端口 |
| 启动报数据库连接失败 | 确认 MySQL 已启动、账号口令与 `application.yml` 一致；或设置环境变量 `DB_USER` / `DB_PASSWORD` |
| 启动报 `Migration checksum mismatch` | 改过已执行过的迁移文件；不要改历史 V1/V2/V3，只能新增 V4 |
| 看不到 SQL 日志 | v1.0 默认关闭；加 `--spring.profiles.active=dev` 开启（会打印请求参数，仅本地用） |
| `keyword=%` 或 `_` 只匹配字面量 | `LikeKeyword.escape` 会转义 LIKE 通配符，这是预期行为（防全量命中） |
| `GET /actuator/info` 返回 404 | 只暴露了 health 端点，属于受控暴露 |
| 旧库升级后报外键失败 | 先执行 `init.sql` 重置；或手工清理孤儿数据后重启 |
| 删除项目后评论查不到 | 预期行为：级联删除后项目已不存在，按 `projectId` 查评论返回 404/40403 |

## 十四、已知限制

- 关键字搜索使用 `LIKE '%关键字%'`，前导 `%` 用不上索引；数据量大时应改全文索引/搜索引擎。
- 分页 `page` 无上限（`size` 上限 100 已兜底），超大页码查询会变慢。
- 仓库配置里的数据库口令默认值仅限本地教学库，生产环境必须用环境变量覆盖并关闭 Swagger / dev profile。
- 演示项目未做鉴权与多租户隔离；生产化需引入认证授权、审计与限流。

## 十五、版本记录

| 版本 | 日期 | 说明 |
|---|---|---|
| **v1.0.0** | 2026-12-28 | 第 5 周收尾发布：代码清理与缺陷修复（默认关闭 SQL 日志、V3 外键、分页上限、常量提取、OpenAPI 元信息）、测试 81 个、README v1.0、OpenAPI 与 Postman 集合、演示记录、标签 `v1.0.0` |
| v0.4.0 | 2026-12-20 | 第 4 周：评论模块、三表关联查询、状态机与流转日志、事务与级联删除，测试 77 个 |
| v0.3.0 | 2026-12-13 | 第 3 周：MySQL + MyBatis-Plus + Flyway + 分页搜索 + 事务 + 分支/PR 流程，测试 35 个 |
| v0.2.0 | 2026-12-06 | 第 2 周：统一响应、全局异常、参数校验、OpenAPI、18 个测试 |
| v0.1.0 | 2026-11-29 | 第 1 周：第一个 Task API（内存版） |
