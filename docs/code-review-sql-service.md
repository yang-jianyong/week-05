# 代码审查报告

**审查范围**：`D:\project\java\week04\src\main`（重点：`resources/mapper/CommentMapper.xml`、`mapper/CommentMapper.java`、`service/TaskService.java`、`service/ProjectService.java`、`service/CommentService.java`、`resources/application.yml`）
**审查时间**：2026-12-20
**审查方式**：Java 代码审查 Skill（`java-code-review-report` v1.0.0）——规则库 `references/review-rules.md` 人工审查 + `scripts/scan_patterns.py` 初筛 13 条候选逐条复核
**审查重点**：SQL 注入、硬编码、事务（不涉及修改代码，仅出报告）

## 一、问题摘要

| 严重级别 | 数量 | 简要说明 |
|----------|------|----------|
| Critical | 0 | SQL 注入维度全部通过：无 `${}`、无字符串拼接 SQL、无 `last()/apply()`、LIKE 已参数化并转义 |
| High | 0 | 4 处 `@Transactional` 均为 public 方法、由 Controller 外部调用、`rollbackFor = Exception.class`，无自调用失效 |
| Medium | 2 | 默认配置把完整 SQL 参数打到控制台；数据库默认口令写进配置文件 |
| Low | 3 | `"system"` 魔术字符串；无外键下"先查后删"并发可能留孤儿数据；分页上限未在插件侧兜底 |

**总体结论**：**无阻断项，可以保留当前实现。** SQL 注入与事务两个重点维度没有发现问题；2 条 Medium 都属于配置项，改动小、建议本次修复（尤其仓库已推送 GitHub）。3 条 Low 可计划处理或作为已知取舍写入文档。

## 二、问题详情

### [MED-01] 主配置默认开启 SQL 日志，会把业务数据和请求参数写进日志

- **级别**：Medium
- **类别**：代码质量 / 日志安全
- **位置**：`src/main/resources/application.yml:50`（`mybatis-plus.configuration.log-impl: org.apache.ibatis.logging.stdout.StdOutImpl`）
- **问题描述**：`StdOutImpl` 会把每条 SQL 的 `Preparing:` 和 `Parameters:` 原样打印到控制台，参数里包含评论内容、作者、任务标题等用户输入。注释写的是"开发期把真实 SQL 打到控制台……上线换成 NoLoggingImpl"，但配置里只有一个默认 profile，**没有真正分出开发/生产**，任何环境启动都会打印。
- **风险**：日志被采集到日志平台后，用户评论正文、项目/任务标题等数据会长期留存并可被有日志权限的人检索；生产环境同时带来大量日志噪声和磁盘占用。本条与 SQL 注入无关（`#{}` 绑定本身安全），属于数据经日志外泄。
- **疑似度**：确定（配置直接可见；是否算事故取决于是否上线、日志是否外发）
- **修复建议**：
  ```yaml
  # application.yml —— 默认关闭，安全兜底
  mybatis-plus:
    configuration:
      log-impl: org.apache.ibatis.logging.nologging.NoLoggingImpl
  ```
  ```yaml
  # 新增 application-dev.yml —— 只在开发时用 spring.profiles.active=dev 打开
  mybatis-plus:
    configuration:
      log-impl: org.apache.ibatis.logging.stdout.StdOutImpl
  logging:
    level:
      com.example.taskapi: DEBUG
  ```
  测试配置 `src/test/resources/application.yml:37` 已经是 `NoLoggingImpl`，无需改。
- **优先级**：本次（计划）

### [MED-02] 数据库账号与默认口令写进配置文件

- **级别**：Medium
- **类别**：硬编码（凭证 / 连接信息）
- **位置**：
  - `src/main/resources/application.yml:21` `username: ${DB_USER:root}`
  - `src/main/resources/application.yml:23` `password: ${DB_PASSWORD:123456}`
  - `src/test/resources/application.yml:12-13` `username: ${DB_USER:root}`、`password: ${DB_PASSWORD:123456}`
  - `src/main/resources/application.yml:20` 连接串中默认 `localhost:3306/task_api`（同条目合并）
- **问题描述**：连接串已改成 `${DB_URL:...}` 占位（上一轮审查采纳项），方向是对的；但 `:` 后面仍保留了可用的默认账号 `root` 和口令 `123456`。这等于环境变量没配时**静默回退到弱口令**，而不是启动失败提示配置缺失。仓库是公开的 GitHub 仓库，默认口令随代码一起公开。
- **风险**：① 运维忘了配 `DB_PASSWORD` 时应用能正常启动并连上，问题被掩盖；② 仓库公开后，默认口令 `root/123456` 配合 `localhost` 暴露了本地/教学环境凭据；③ 若有人照搬到内网且未改口令，等于开放数据库。注意：这不是"真实生产密钥泄露"（当前为本机教学库），所以定 Medium 而非 Critical。
- **疑似度**：确定（配置直接可见）
- **修复建议**：
  ```yaml
  # application.yml —— 去掉默认值，缺失时启动即报错，避免静默回退弱口令
  spring:
    datasource:
      url: ${DB_URL}
      username: ${DB_USER}
      password: ${DB_PASSWORD}
  ```
  ```yaml
  # 本地教学开箱即用：把默认值放进 application-local.yml，并加入 .gitignore
  # 启动时 --spring.profiles.active=local 或设置 SPRING_PROFILES_ACTIVE=local
  spring:
    datasource:
      url: jdbc:mysql://localhost:3306/task_api?createDatabaseIfNotExist=true&useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true&rewriteBatchedStatements=true
      username: root
      password: 123456
  ```
  如果为了"克隆即跑"坚持保留默认值，至少在 README 明确标注"仅限本地教学，禁止用于任何共享/生产环境"，并给 `useSSL=false&allowPublicKeyRetrieval=true` 加上"生产必须改 true / 移除"的注释。
- **优先级**：本次（计划）

### [LOW-01] 操作人默认值 `"system"` 是散落的魔术字符串

- **级别**：Low
- **类别**：硬编码 / 魔术字符串
- **位置**：`src/main/java/com/example/taskapi/service/TaskService.java:200-201`；对应列默认值在 `src/main/resources/db/migration/V2__comment_and_status_log.sql:40`
- **问题描述**：`request.operator() == null || request.operator().isBlank() ? "system" : request.operator().trim()` 中 `"system"` 直接写在业务逻辑里，和 DDL 里的 `DEFAULT 'system'` 是两处独立维护的字面量。
- **风险**：以后想改默认操作人（例如统一成 `anonymous`）需要同时改 Java 和迁移脚本，漏改一处会出现"接口传空写 system、库里默认也是 system"看似一致实则来源不同；对比之前的 `"TODO"` 已收敛到 `TaskStatus` 枚举，这里属于同一类遗漏。
- **疑似度**：确定
- **修复建议**：
  ```java
  // TaskService 顶部
  private static final String DEFAULT_OPERATOR = "system";

  // 方法内
  log.setOperator(request.operator() == null || request.operator().isBlank()
          ? DEFAULT_OPERATOR : request.operator().trim());
  ```
  迁移脚本已执行，无需改 DDL；如需一致，后续迁移里可加注释说明两者对齐。
- **优先级**：建议

### [LOW-02] 无数据库外键，应用层"先查后删"在并发下可能留下孤儿数据

- **级别**：Low
- **类别**：代码质量 / 事务与数据一致性
- **位置**：
  - `src/main/java/com/example/taskapi/service/ProjectService.java:109-126`（`delete`：先 `selectList` 拿 `taskIds`，再按快照删评论/日志，最后按 `project_id` 删任务）
  - `src/main/java/com/example/taskapi/service/TaskService.java:223-229`（`delete`：先 `requireTask`，再删评论/日志/任务）
  - `src/main/java/com/example/taskapi/service/CommentService.java:42-51`（`create`：先 `requireTask` 再插入，中间没有锁）
  - 数据库侧：`V1__init_schema.sql` / `V2__comment_and_status_log.sql` 均无 FK
- **问题描述**：级联删除与"评论必须挂在存在的任务下"都靠事务内的应用逻辑保证。`ProjectService.delete` 的 `taskIds` 是一次快照查询（普通 SELECT，不加锁），随后执行 `DELETE FROM task WHERE project_id = ?` 是当前读——如果两次操作之间另一个事务提交了一条新任务，这条任务会被删掉，但它的评论不在 `taskIds` 快照里，不会被删。同理 `CommentService.create` 在 `requireTask` 和 `insert` 之间任务被删除，会插入一条孤儿评论。单机教学场景几乎不会触发，属于边界情况。
- **风险**：孤儿评论会永远查不到对应任务却占用空间，`GET /api/comments` 的 JOIN 也查不出（INNER JOIN），形成"数据存在但不可见"；靠现有 4 个 `CascadeDeleteTest` 测不出来，因为它们都是串行调用。
- **疑似度**：疑似（取决于是否允许并发写；当前无并发压测，属潜在风险）
- **修复建议**：最稳妥是在新迁移里补外键，由数据库兜底：
  ```sql
  -- V3__add_foreign_keys.sql（示例，仅新建库或数据干净时执行）
  ALTER TABLE task
    ADD CONSTRAINT fk_task_project FOREIGN KEY (project_id) REFERENCES project (id) ON DELETE CASCADE;
  ALTER TABLE task_comment
    ADD CONSTRAINT fk_comment_task FOREIGN KEY (task_id) REFERENCES task (id) ON DELETE CASCADE;
  ALTER TABLE task_status_log
    ADD CONSTRAINT fk_log_task FOREIGN KEY (task_id) REFERENCES task (id) ON DELETE CASCADE;
  ```
  若坚持保留"无外键"的教学设计，则退一步：`ProjectService.delete` 改为按项目关联子查询直接删子表，避免依赖快照，并在 `er.md` 把并发边界写成已知限制：
  ```java
  // 不依赖 taskIds 快照：按 projectId 直接关联删除（示例，需要对应 XML/注解 SQL）
  // DELETE c FROM task_comment c JOIN task t ON t.id = c.task_id WHERE t.project_id = #{projectId}
  // DELETE l FROM task_status_log l JOIN task t ON t.id = l.task_id WHERE t.project_id = #{projectId}
  ```
- **优先级**：计划（教学项目可记为已知取舍）

### [LOW-03] 分页上限只在 Controller 校验，插件侧没有兜底

- **级别**：Low
- **类别**：代码质量 / 分页安全（潜在 DoS）
- **位置**：`src/main/java/com/example/taskapi/config/MybatisPlusConfig.java:25`；`CommentController.java:71-72,85-86`、`ProjectController.java:82-83,119-120`、`TaskController.java:75-76`（`@Min(1)` / `@Max(100)`）
- **问题描述**：HTTP 入口的 `size` 已限制 1–100，这点没问题；但 `PaginationInnerInterceptor` 没设 `maxLimit`，`page` 也没有上限。以后新增接口忘了加 `@Max`、或内部直接调用 Service 传入大 `size`/超大页码时，分页插件会放行，生成 `LIMIT 0,1000000` 或极大 offset 的慢查询。
- **风险**：外部恶意构造 `page=10000000` 会让 MySQL 扫描并丢弃大量行；`size` 一旦在某处漏校验就可拖垮数据库。属于防御纵深，不是当前接口已存在的漏洞。
- **疑似度**：疑似（当前所有入口都已校验；风险来自后续扩展）
- **修复建议**：
  ```java
  // MybatisPlusConfig.java
  PaginationInnerInterceptor pagination = new PaginationInnerInterceptor(DbType.MYSQL);
  pagination.setMaxLimit(100L);          // 兜底：任何地方传 size>100 都按 100 查
  interceptor.addInnerInterceptor(pagination);
  ```
  `page` 可另加业务上限校验（如 `@Max(10000)`）或分页插件 `setOverflow(true)` 在越界时返回空页。
- **优先级**：建议

## 三、其他建议与审查记录

### 1. 已通过检查的 SQL 注入点（逐项核对）

| 位置 | 写法 | 结论 |
|---|---|---|
| `CommentMapper.xml:30-31` | `LIKE CONCAT('%', #{keyword}, '%')` | 预编译绑定，安全；关键字已在 `CommentService.java:87` 经 `LikeKeyword.escape` 转义通配符 |
| `CommentMapper.xml:34,37` | `#{taskId}`、`#{projectId}` | 预编译绑定，安全 |
| `CommentMapper.xml:40` | `ORDER BY c.id DESC` | 固定排序，不接收外部排序字段 |
| `CommentMapper.java:37-38` | `@Select("... WHERE t.project_id = #{projectId}")` | 注解 SQL 用 `#{}`，安全 |
| `TaskService/ProjectService/CommentService` | 全部 `LambdaQueryWrapper` / `LambdaUpdateWrapper` 按方法引用指定列，条件参数化 | 无 `eq(列名, 值)` 字符串列名、无 `last()`、无 `apply()`、无 `${}` |
| `GlobalExceptionHandler` | 无 SQL 拼接 | 正则命中的 `"不支持 " + e.getMethod()` 是响应文案，非 SQL |

**结论**：SQL 注入维度 0 问题；`${}` 全项目仅在 `application.yml`（Spring 配置占位）与 `@Value("${app.version}")`（Spring 占位）出现，与 MyBatis 无关。

### 2. 事务检查记录

| 方法 | 注解 | 外部调用 | 回滚规则 | 结论 |
|---|---|---|---|---|
| `TaskService.changeStatus`（L157） | `@Transactional(rollbackFor = Exception.class)` | `TaskController` 调 | 异常穿出 | 通过 |
| `TaskService.delete`（L223） | 同上 | `TaskController` 调 | 异常穿出 | 通过 |
| `ProjectService.delete`（L109） | 同上 | `ProjectController` 调 | 异常穿出 | 通过 |
| `ProjectService.createWithFirstTask`（L153） | 同上 | `ProjectController` 调 | 异常穿出 | 通过 |

无同类内部自调用、无 `catch` 吞异常、事务内无 HTTP/RPC 调用、`rollbackFor = Exception.class` 写法正确。另需说明：`TaskService.changeStatus` 把 note 长度校验故意放在 UPDATE 之后（L189-193），是本周事务演示点；生产代码建议把校验前置（DTO 加 `@Size` 或 before-write 校验），此处仅作说明，不列为问题。

### 3. Skill 脚本初筛 13 条候选的复核结论（全部误报）

| 类别 | 条数 | 命中内容 | 判决理由 |
|---|---|---|---|
| `DYNAMIC_TABLE` | 8 | `throw new BusinessException(..., "任务 " + id + " 不存在")` 等异常文案拼接（`GlobalExceptionHandler:92`、`CommentService:96/102/108`、`ProjectService:181/199`、`TaskService:241/246`） | 拼的是给调用方看的错误消息，不进入任何 SQL；误报 |
| `MYBATIS ${}` | 4 | `@Value("${app.version}")`、`application.yml` 的 `${DB_URL:...}`、`${DB_USER:root}`、`${DB_PASSWORD:123456}` | Spring 配置占位符，不是 MyBatis 文本替换；其中 3 条是上一轮"连接信息外置"采纳后的写法；误报（但口令默认值是 MED-02 的独立问题） |
| `SELECT *` | 1 | `CommentMapper.xml:9` 注释"列名显式列出，不用 SELECT *" | 命中的是注释文字，真实 SQL 9 列全部显式列出；误报 |

### 4. 其他（不单列编号）建议

- `ProjectService.requireNameUsableBy`（L191-201）是"先查重再插入"，并发下仍可能撞唯一索引；当前 `GlobalExceptionHandler` 已把 `DuplicateKeyException` 映射为 `PROJECT_NAME_DUPLICATE`，行为正确，可保持现状。
- `ProjectService.delete` 把 `taskIds` 装入 `IN (...)`，项目下任务极多时 SQL 会很长；教学规模无影响，后续可改子查询。
- 测试库配置 `application.yml:11` 的连接串与主库共用 `DB_USER` / `DB_PASSWORD`，仅 `TEST_DB_URL` 分开；隔离已够用，无需修改。

## 四、修复顺序建议

1. **MED-02** 去掉配置里的默认口令（改 `${DB_USER}` / `${DB_PASSWORD}`，本地默认值移到不入库的 `application-local.yml`）——涉及仓库公开，优先级最高。
2. **MED-01** 默认关闭 SQL 日志，`StdOutImpl` 挪到 `application-dev.yml`——一行配置改动，防止用户数据进日志。
3. **LOW-01** 提取 `DEFAULT_OPERATOR` 常量——顺手改，和 `TaskStatus` 枚举同一思路。
4. **LOW-02 / LOW-03** 记入 `docs/er.md` 已知限制，或按需补外键迁移与 `maxLimit`。

---

> 本次审查按 Skill 要求**未修改任何被审查代码**，仅产出本报告。报告本身尚未提交 Git（工作区新增文件），提交与 `week-04` 标签是否跟随由项目负责人决定。
