package com.example.taskapi;

import com.example.taskapi.mapper.CommentMapper;
import com.example.taskapi.mapper.TaskMapper;
import com.example.taskapi.model.Comment;
import com.example.taskapi.model.Task;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * V3 外键约束验收（第 5 周代码审查采纳项 LOW-02）。
 *
 * <p>以前"评论必须挂在存在的任务下、任务必须挂在存在的项目下"只靠 Service 先查再插，
 * 并发下仍可能留下孤儿行。V3 迁移在数据库层补了外键（ON DELETE CASCADE），
 * 这两个用例绕过 Service 直接调 Mapper，验证数据库自己会拒绝孤儿数据。
 */
@SpringBootTest
class ForeignKeyConstraintTest {

    @Autowired
    private CommentMapper commentMapper;

    @Autowired
    private TaskMapper taskMapper;

    @Test
    @DisplayName("V3 外键兜底：直接插 task_id 不存在的评论，数据库拒绝（DataIntegrityViolationException）")
    void commentWithoutTask_rejectedByDatabase() {
        Comment orphan = new Comment();
        orphan.setTaskId(999999L);
        orphan.setContent("孤儿评论");
        orphan.setAuthor("测试");

        assertThatThrownBy(() -> commentMapper.insert(orphan))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("V3 外键兜底：直接插 project_id 不存在的任务，数据库拒绝（DataIntegrityViolationException）")
    void taskWithoutProject_rejectedByDatabase() {
        Task orphan = new Task();
        orphan.setProjectId(999999L);
        orphan.setTitle("孤儿任务");
        orphan.setStatus("TODO");

        assertThatThrownBy(() -> taskMapper.insert(orphan))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
