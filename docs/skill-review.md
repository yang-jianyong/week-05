# Skill 使用与验证记录（v1.0）

> 第 5 周交付物之一：记录用**现成 Skill** 辅助审查代码/SQL/测试 → 人工筛选只采纳正确内容 → 修复 → 运行测试 → 复审的完整过程。

## 1. 使用的 Skill

| 项 | 内容 |
|---|---|
| Skill | `java-code-review-report`（显示名「Java 代码审查」，v1.0.0） |
| 来源 | WorkBuddy 技能市场（`_skillhub_meta.json`: `"source": "marketplace"`, `skillId: skill_2127959083222437888`） |
| 安装位置 | 用户级：`C:\Users\Yang_\.workbuddy\skills\java-code-review-report\`（不在项目仓库内） |
| 组成部分 | `SKILL.md`（5 步工作流）、`references/review-rules.md`（规则库）、`references/report-format.md`（报告模板）、`scripts/scan_patterns.py`（初筛脚本） |
| 工作流 | 确定范围 → 加载规则库 → 脚本初筛 → 逐维度人工审查 → 按模板出报告；**脚本输出只是候选，必须人工复核上下文** |

复审命令（在工作区任意终端可复跑）：

```bash
cd /d/project/java/week05
python "C:\Users\Yang_\.workbuddy\skills\java-code-review-report\scripts\scan_patterns.py" src/main --ext .java,.xml,.yml --format md --max 200
```

## 2. 第一轮审查（第 4 周，历史摘要）

第 4 周首次使用该 Skill 审查 `CommentMapper.xml` 与 `src/main` 下 SQL/Service，完整报告留档在 [`docs/code-review-sql-service.md`](code-review-sql-service.md)。

- Skill 给出 **19 条建议**（按规则库人工审查 6 条：Medium 3、Low 3；脚本初筛 13 条候选）
- 人工逐条判定：**采纳 4 条、驳回 15 条**（每条写明理由）
- 采纳并修复的 4 条：
  1. 连接串写死 → 改为 `${DB_URL:...}` 环境变量占位
  2. 状态字符串 `"TODO"/"DOING"/"DONE"` 散落三处 → 收敛为 `TaskStatus` 枚举
  3. 流转说明上限 `200` 在判断和提示语各写一遍 → 提取 `TaskService.MAX_NOTE_LENGTH`
  4. LIKE 关键字未转义（`keyword=%` 命中全部）→ 新增 `LikeKeyword.escape`，补 3 个回归用例
- 验证：测试 74 → **77 通过**；冒烟 29/29；反证（把转义改回原样）新用例立即变红
- 典型驳回：`idx_log_task(task_id)` 已隐含 `(task_id, id)` 顺序，无需新建联合索引；异常文案拼接被误判为动态表名拼接

## 3. 第二轮审查（第 5 周 v1.0 冻结前）

### 3.1 审查范围

`src/main`（重点：`resources/mapper/CommentMapper.xml`、`mapper/CommentMapper.java`、`service/*.java`、`resources/application.yml`、`config/*`）

### 3.2 脚本初筛结果：13 条候选，人工复核全部为误报

| 类别 | 条数 | 命中示例 | 驳回理由 |
|---|---|---|---|
| `DYNAMIC_TABLE` | 8 | `GlobalExceptionHandler` 的 `"不支持 " + e.getMethod()`、各 Service 的 `"任务 " + id + " 不存在"`、`"项目名称 " + name + " 已存在"` | 拼的是返回给调用方的错误文案，不进入任何 SQL；规则 §4.4 要求的是表名拼接，非此类 |
| `MYBATIS ${}` | 4 | `@Value("${app.version}")`、`application.yml` 的 `${DB_URL:...}`、`${DB_USER:root}`、`${DB_PASSWORD:...}` | Spring 配置占位符，不是 MyBatis 文本替换；MyBatis XML 全量使用 `#{}` |
| `SELECT *` | 1 | `CommentMapper.xml:9` 注释文字「列名显式列出，不用 SELECT *」 | 命中的是注释；真实 SQL 显式列出 9 列 |

> 说明：`${DB_PASSWORD:...}` 这条同时引出了下文的 MED-02（默认口令）判断，属于"命中类别误报、但内容有价值"的情况，人工单独处理。

### 3.3 人工审查采纳并修复的 4 项

| 编号 | 问题 | 修复落地 | 对应测试 |
|---|---|---|---|
| MED-01 | 主配置默认 `StdOutImpl`，会把评论正文等 SQL 参数打进日志 | `application.yml` 改 `NoLoggingImpl`；新增 `application-dev.yml`（显式 `--spring.profiles.active=dev` 才打印 SQL） | 全量回归 81/81；默认启动日志不再含 SQL 参数 |
| LOW-01 | 默认操作人 `"system"` 是散落的魔术字符串 | `TaskService.DEFAULT_OPERATOR` 常量，与 V2 列默认值对齐 | `TaskStatusFlowTest` 中「不传 operator → 默认 system」 |
| LOW-02 | 无数据库外键，"先查后删"在并发下可能留孤儿数据 | 新增 `V3__add_foreign_keys.sql`（清孤儿 + 3 条外键 `ON DELETE CASCADE`）；`ErrorCode.DATA_CONFLICT(40903)`；`GlobalExceptionHandler` 处理 `DataIntegrityViolationException` 返回 409 | 新增 `ForeignKeyConstraintTest`(2) 绕过 Service 直接插孤儿验证数据库拒绝；`CascadeDeleteTest`(4) 回归通过 |
| LOW-03 | 分页上限只靠 Controller 的 `@Max(100)`，插件未兜底 | `MybatisPlusConfig` 设置 `PaginationInnerInterceptor.setMaxLimit(100L)` | `PagingApiTest`、`TaskPageSearchTest` 中 `size=101 → 400` 回归通过 |

### 3.4 暂缓处理并说明理由的 1 项

| 编号 | 问题 | 处理 | 理由 |
|---|---|---|---|
| MED-02 | `application.yml` / 测试配置保留了默认账号口令 `root` / `123456` | **保留默认值 + 显著安全提示**，未删除 | ① 第 5 周验收标准要求「按 README 在 15 分钟内初始化并启动」，默认值保证克隆后开箱即跑；② 口令仅指向本机教学库，配置已用 `${DB_PASSWORD:...}` 占位，环境变量可覆盖；③ README「配置说明」与「已知限制」已明确标注：生产/共享环境必须覆盖口令并关闭 Swagger 与 dev profile。若部署到非教学环境，应按 MED-02 建议移除默认值或移入不入库的 `application-local.yml` |

### 3.5 v1.0 顺带的工程收尾（非 Skill 建议）

- 新增 `OpenApiConfig`：OpenAPI 标题从默认 `OpenAPI definition` / `v0` 改为「任务管理 API」/ `1.0.0`
- `scripts/check-api.sh` 增加版本号断言（30 项），文档检查地址改为跟随 `BASE_URL`
- `init.sql` 说明更新到 V1 + V2 + V3
- 新增 `HealthApiTest`(2)：验证 `/api/health` 版本与统一错误外壳（404 / 40402）

## 4. 验证结果

| 验证项 | 命令 / 方式 | 结果 |
|---|---|---|
| 全量测试 | `mvn test`（或 VS Code 测试面板 Run All） | **81 / 81 通过**（原 77 + 新增 4） |
| 冒烟脚本 | `BASE_URL=http://127.0.0.1:18080/api bash scripts/check-api.sh` | **30 / 30 通过** |
| 空库启动 | `mysql -uroot -p < init.sql` → 启动 `task-api-1.0.0.jar` | Flyway 执行 V1→V2→V3 全部成功（`flyway_schema_history` 3 行 success=1） |
| 外键生效 | `information_schema.KEY_COLUMN_USAGE` | 3 条外键：`fk_task_project`、`fk_comment_task`、`fk_log_task` |
| 复审扫描 | 重跑 `scan_patterns.py` | 仍为 **13 条候选**（与 3.2 一致），无新增 |
| 反证（事务） | 注释 `TaskService.changeStatus` 的 `@Transactional` 跑 `TaskStatusTxTest` | 2 个用例失败（`expected: "TODO" but was: "DOING"`），恢复后 4/4 通过 |

## 5. 人工筛选原则（为什么只采纳正确的）

1. **先看数据流**：只有进入 SQL 拼接/动态表名/排序字段的用户输入才算注入风险；异常文案拼接、Spring 配置占位符不算。
2. **看规则库例外条款**：测试数据、协议常量、有命名的常量类按规则不报；重复出现的业务字面量才报。
3. **看修复收益与验收约束**：如 MED-02 在"安全最佳实践"与"15 分钟开箱验收"之间取平衡，保留默认值但必须写清风险和覆盖方式。
4. **改了必须有测试兜底**：本轮 4 项修复均对应已有或新增用例，且全量回归通过；能反证的点（事务、LIKE 转义）做了改坏变红的验证。

## 6. 验收时怎么核对

1. 打开本文件，从 §3.2 表看起：13 条误报类别与驳回理由是否站得住；
2. 复跑 §1 的扫描命令，输出应为 `Total candidates: 13`，与 §3.2 一一对应；
3. 打开 §3.3 的落地文件：`application.yml`（NoLoggingImpl）、`application-dev.yml`、`TaskService.DEFAULT_OPERATOR`、`V3__add_foreign_keys.sql`、`MybatisPlusConfig`（maxLimit）、`ForeignKeyConstraintTest`；
4. VS Code 测试面板 Run All → **81 passed**，`docs/demo.md` 的演示结果与本次实际输出一致。
