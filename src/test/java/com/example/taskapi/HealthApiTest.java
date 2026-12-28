package com.example.taskapi;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * v1.0 收尾验收：健康检查与统一错误外壳。
 *
 * <p>两个用例分别对应第 5 周任务 1 的"统一返回格式、统一异常"：
 * <ol>
 *   <li>GET /api/health：能读到 application.yml 的 app.version，证明配置注入正常</li>
 *   <li>访问不存在的接口：走 GlobalExceptionHandler，返回统一 ApiResponse 而不是 Tomcat 默认错误页</li>
 * </ol>
 */
@SpringBootTest
@AutoConfigureMockMvc
class HealthApiTest {

    @Autowired
    private MockMvc mvc;

    @Test
    @DisplayName("GET /api/health：200，返回 status=UP、version=1.0.0、app=task-api")
    void health_returnsVersion() throws Exception {
        mvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.version").value("1.0.0"))
                .andExpect(jsonPath("$.app").value("task-api"));
    }

    @Test
    @DisplayName("统一错误格式：不存在的接口 → 404，code=40402，data=null，message=接口不存在")
    void unknownPath_returnsUnifiedError() throws Exception {
        mvc.perform(get("/api/not-exist"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40402))
                .andExpect(jsonPath("$.message").value("接口不存在"))
                .andExpect(jsonPath("$.data").value(nullValue()))
                .andExpect(jsonPath("$.timestamp").exists());
    }
}
