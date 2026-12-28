# v1.0 演示记录（第 5 周周末验收）

> 演示时间：2026-12-28
> 环境：Windows + Git Bash，JDK 25（编译目标 17），Maven 3.10，MySQL 8.0.46
> 演示方式：从空库开始 → 启动应用 → 自动迁移建表 → 冒烟脚本走核心流程 → 测试全量回归
> 说明：为了不和本机已占用的 8080 冲突，本次演示用 `--server.port=18080`；按 README 正常启动时用默认 8080 即可。

## 0. 演示前状态

```bash
# 空库重置：删除并重建 task_api / task_api_test 两个库
mysql -uroot -p < init.sql
```

结果：两个库均为空库（无业务表），表结构完全交给应用启动时的 Flyway。

## 1. 启动应用（Flyway 自动初始化）

```bash
java -jar target/task-api-1.0.0.jar --server.port=18080
```

本次启动后核对数据库（等价于看启动日志里的 `Migrating schema ... to version 1/2/3`）：

```sql
-- 迁移历史：3 条迁移全部成功
SELECT installed_rank, version, description, success FROM task_api.flyway_schema_history ORDER BY installed_rank;
```

实际输出：

| installed_rank | version | description | success |
|---|---|---|---|
| 1 | 1 | init schema | 1 |
| 2 | 2 | comment and status log | 1 |
| 3 | 3 | add foreign keys | 1 |

```sql
SHOW TABLES FROM task_api;
```

实际输出 5 张表：`flyway_schema_history`、`project`、`task`、`task_comment`、`task_status_log`。

```sql
SELECT TABLE_NAME, CONSTRAINT_NAME, REFERENCED_TABLE_NAME
FROM information_schema.KEY_COLUMN_USAGE
WHERE TABLE_SCHEMA = 'task_api' AND REFERENCED_TABLE_NAME IS NOT NULL;
```

实际输出 3 条外键：

| 表 | 约束 | 引用 |
|---|---|---|
| `task` | `fk_task_project` | `project` |
| `task_comment` | `fk_comment_task` | `task` |
| `task_status_log` | `fk_log_task` | `task` |

## 2. 健康检查

```bash
curl http://127.0.0.1:18080/api/health
```

实际返回：

```json
{"status":"UP","version":"1.0.0","app":"task-api"}
```

## 3. 核心流程冒烟（30 项断言）

```bash
BASE_URL=http://127.0.0.1:18080/api bash scripts/check-api.sh
```

实际结果摘要：

| 分组 | 断言数 | 演示内容 |
|---|---|---|
| 0. 服务在线 | 2 | 健康检查 200；`version=1.0.0` |
| 1. 项目管理 | 3 | 新增项目 201、返回自增 id、重名 409 |
| 2. 任务与分页 | 3 | 建 3 条任务、`size=2` 只返回 2 条、`total` 是总数 3 |
| 3. 评论与关联查询 | 9 | 新增评论 201、任务不存在 404、内容空白 400、按任务查询、三表 JOIN 带出任务标题/项目名称、项目概览 `taskCount=3`/`commentCount=1` |
| 4. 状态机 | 5 | TODO→DOING 200、DOING→DONE 200、DONE→TODO 409、日志 2 条、PUT 带 status 被拒 400 |
| 5. 事务回滚 | 3 | note 201 字 → 400、状态回滚为 TODO、无残留日志 |
| 6. 级联删除 | 3 | 删项目 204、任务评论随项目删除（404）、按已删项目查评论 404 |
| 7. 文档 | 2 | `/v3/api-docs` 200、`/swagger-ui.html` 200 |
| **合计** | **30** | **30 通过 / 0 失败** |

脚本结束自动清理了它创建的演示项目，数据库回到空业务数据状态。

## 4. OpenAPI 文档导出

```bash
curl -s http://127.0.0.1:18080/v3/api-docs -o docs/openapi.json
```

核对结果：OpenAPI `3.1.0`，标题「任务管理 API」，version `1.0.0`，13 个 path、20 个操作（19 个业务接口 + `/api/health`）。静态文件已提交在 `docs/openapi.json`。

## 5. 自动化测试回归

```bash
mvn test
```

实际结果：

```
Tests run: 81, Failures: 0, Errors: 0, Skipped: 0
```

13 个测试类：`ActuatorHealthTest`(2)、`CascadeDeleteTest`(4)、`CommentApiTest`(11)、`CommentJoinQueryTest`(9)、`ForeignKeyConstraintTest`(2)、`HealthApiTest`(2)、`PagingApiTest`(6)、`ProjectApiTest`(12)、`ProjectTxTest`(2)、`TaskApiTest`(7)、`TaskPageSearchTest`(9)、`TaskStatusFlowTest`(11)、`TaskStatusTxTest`(4)。

## 6. Skill 使用

- 使用现成 Skill：`java-code-review-report`（Java 代码审查 v1.0.0）
- 命令：`python "C:\Users\Yang_\.workbuddy\skills\java-code-review-report\scripts\scan_patterns.py" src/main --ext .java,.xml,.yml --format md --max 200`
- 结果：初筛 13 条候选，逐条复核全部为误报；人工审查采纳并修复 4 项（默认 SQL 日志、`"system"` 常量、V3 外键、分页上限）
- 详细记录见 [`docs/skill-review.md`](skill-review.md)

## 7. 演示后收尾

- 停止临时启动的应用进程（演示用的 18080 端口已释放）
- 演示中创建的数据已由 `check-api.sh` 清理；如需恢复彻底空库：`mysql -uroot -p < init.sql` 后重启应用即可

## 8. 第 5 周清单对照

| 清单要求 | 演示中对应证据 |
|---|---|
| 任务管理 API v1.0 | `/api/health` 返回 `version=1.0.0`；`pom.xml` 版本 `1.0.0` |
| 从空库初始化并启动 | 第 0、1 节：`init.sql` 重置 → 启动 → Flyway 历史 3 条成功 |
| 演示 CRUD、分页、异常、Skill 使用 | 第 3 节 30 项冒烟（含分页、400/404/409 异常）+ 第 6 节 Skill 记录 |
| 至少 15 个测试 | 第 5 节：13 个测试类 81 个用例全部通过 |
| 可演示的任务管理 API + API 集合 | Swagger UI、`docs/openapi.json`、`docs/task-api.postman_collection.json` |
| Git 标签 v1.0.0 | 发布提交打附注标签 `v1.0.0` 并推送 GitHub |
