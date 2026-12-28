-- ============================================================
-- V3：补上外键约束（第 5 周 v1.0 代码审查采纳项 LOW-02）
--
-- 背景：
--   V1 / V2 建表时没有外键，级联删除靠 Service 事务保证（见 docs/er.md）。
--   代码审查指出：无外键时，"先查后删"在并发下可能留下孤儿数据，
--   由数据库兜底更稳妥。V1 / V2 已执行过，不能改内容，所以新增 V3。
--
-- 内容：
--   1. 清理可能已存在的孤儿数据（正常业务不会出现，防止历史库加约束失败）
--   2. 给三条 1:N 关系加外键，ON DELETE CASCADE（删父行时子行自动删）
-- ============================================================

-- 1. 清理孤儿数据（顺序：评论/日志 → 任务 → 项目）
DELETE c FROM task_comment c
    LEFT JOIN task t ON t.id = c.task_id
    WHERE t.id IS NULL;

DELETE l FROM task_status_log l
    LEFT JOIN task t ON t.id = l.task_id
    WHERE t.id IS NULL;

DELETE t FROM task t
    LEFT JOIN project p ON p.id = t.project_id
    WHERE p.id IS NULL;

-- 2. 外键约束（与被引用列类型一致：BIGINT UNSIGNED）
ALTER TABLE task
    ADD CONSTRAINT fk_task_project FOREIGN KEY (project_id)
    REFERENCES project (id) ON DELETE CASCADE;

ALTER TABLE task_comment
    ADD CONSTRAINT fk_comment_task FOREIGN KEY (task_id)
    REFERENCES task (id) ON DELETE CASCADE;

ALTER TABLE task_status_log
    ADD CONSTRAINT fk_log_task FOREIGN KEY (task_id)
    REFERENCES task (id) ON DELETE CASCADE;
