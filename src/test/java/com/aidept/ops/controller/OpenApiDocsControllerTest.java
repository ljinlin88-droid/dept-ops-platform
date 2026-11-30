package com.aidept.ops.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OpenApiDocsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void testChineseApiDocsPageAndEnrichedOpenApiJson() throws Exception {
        mockMvc.perform(get("/api-docs.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("中文 API 接口文档")));

        mockMvc.perform(get("/css/api-docs.css"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/js/api-docs.js"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.servers[0].description").value("当前服务地址"))
                .andExpect(jsonPath("$.components.schemas.ManagedSystemRequest.properties.name.description").value("系统名称"))
                .andExpect(jsonPath("$.components.schemas.CategoryRequest.properties.name.description").value("分类名称"))
                .andExpect(jsonPath("$.components.schemas.ServerDeploymentDto.properties.serverIp.description").value("服务器IP或主机名"));
    }
}
