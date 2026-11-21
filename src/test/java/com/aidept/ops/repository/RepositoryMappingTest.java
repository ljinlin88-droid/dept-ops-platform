package com.aidept.ops.repository;

import com.aidept.ops.common.AttachmentBizType;
import com.aidept.ops.common.PromoVideoType;
import com.aidept.ops.common.SystemStatus;
import com.aidept.ops.entity.ManagedSystem;
import com.aidept.ops.entity.ServerDeployment;
import com.aidept.ops.entity.SystemAttachment;
import com.aidept.ops.entity.SystemCategory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
class RepositoryMappingTest {

    @Autowired
    private SystemCategoryRepository categoryRepository;

    @Autowired
    private ManagedSystemRepository systemRepository;

    @Autowired
    private ServerDeploymentRepository deploymentRepository;

    @Autowired
    private SystemAttachmentRepository attachmentRepository;

    @Test
    void testPersistFullGraphAndDistinctSearchByServerIp() {
        SystemCategory category = new SystemCategory();
        category.setName("大模型与智能体");
        category.setCode("LLM_AGENT");
        category.setDescription("部门大模型应用与智能体编排系统");
        category.setSortOrder(10);
        category = categoryRepository.save(category);

        ManagedSystem system = new ManagedSystem();
        system.setCategory(category);
        system.setSystemCode("AI-RAG-01");
        system.setName("企业级知识库问答平台");
        system.setStatus(SystemStatus.RUNNING);
        system.setSummary("面向部门文档的 RAG 检索问答系统");
        system.setDescription("支持多格式知识库入库、向量检索、权限隔离及引用溯源。");
        system.setPromoVideoType(PromoVideoType.LINK);
        system.setPromoVideoUrl("https://intranet.aidept.local/videos/rag-demo.mp4");
        system.setDevOwner("张明");
        system.setDevOwnerContact("zhangming@aidept.local");
        system.setOpsOwner("李华");
        system.setOpsOwnerContact("lihua@aidept.local");
        system.setAccessUrl("https://rag.aidept.local");
        system.setRepoUrl("https://git.aidept.local/ai/rag-hub");

        ServerDeployment prod = new ServerDeployment();
        prod.setEnvName("生产环境");
        prod.setServerIp("10.20.1.11");
        prod.setServerPort("8080");
        prod.setServerSpec("16C 64G / 2xA100 80G / Ubuntu 22.04");
        prod.setDeployPath("/opt/aidept/rag-hub");
        prod.setStartCommand("docker compose up -d");
        prod.setSortOrder(1);
        system.addDeployment(prod);

        ServerDeployment test = new ServerDeployment();
        test.setEnvName("测试环境");
        test.setServerIp("10.20.2.12");
        test.setServerPort("8080");
        test.setServerSpec("8C 32G / 1xL40S / Ubuntu 22.04");
        test.setDeployPath("/opt/aidept/rag-hub-test");
        test.setStartCommand("systemctl restart rag-hub");
        test.setSortOrder(2);
        system.addDeployment(test);

        system = systemRepository.saveAndFlush(system);

        SystemAttachment ppt = new SystemAttachment();
        ppt.setSystem(system);
        ppt.setBizType(AttachmentBizType.PPT);
        ppt.setOriginalName("知识库汇报.pptx");
        ppt.setStoredPath("ppt/202611/sample.pptx");
        ppt.setContentType("application/vnd.openxmlformats-officedocument.presentationml.presentation");
        ppt.setFileSize(2048L);
        attachmentRepository.saveAndFlush(ppt);

        SystemAttachment arch = new SystemAttachment();
        arch.setSystem(system);
        arch.setBizType(AttachmentBizType.ARCHITECTURE);
        arch.setOriginalName("系统架构图.svg");
        arch.setStoredPath("architecture/202611/sample.svg");
        arch.setContentType("image/svg+xml");
        arch.setFileSize(1024L);
        attachmentRepository.saveAndFlush(arch);

        // Search matching child IP should find 1 distinct record even with 2 deployments
        List<ManagedSystem> byIp = systemRepository.searchSystems(null, null, "10.20.2.12");
        assertThat(byIp).hasSize(1);
        assertThat(byIp.get(0).getSystemCode()).isEqualTo("AI-RAG-01");

        // Search matching system name should NOT duplicate across 2 deployments
        List<ManagedSystem> byName = systemRepository.searchSystems(category.getId(), SystemStatus.RUNNING, "知识库");
        assertThat(byName).hasSize(1);

        assertThat(systemRepository.countByCategoryId(category.getId())).isEqualTo(1L);
        assertThat(deploymentRepository.findBySystemIdOrderBySortOrderAscIdAsc(system.getId())).hasSize(2);
        assertThat(attachmentRepository.findBySystemIdOrderByCreatedAtAscIdAsc(system.getId())).hasSize(2);

        // Delete system and verify cascade cleanup
        systemRepository.delete(system);
        systemRepository.flush();

        assertThat(deploymentRepository.findBySystemIdOrderBySortOrderAscIdAsc(system.getId())).isEmpty();
        assertThat(attachmentRepository.findBySystemIdOrderByCreatedAtAscIdAsc(system.getId())).isEmpty();
    }
}
