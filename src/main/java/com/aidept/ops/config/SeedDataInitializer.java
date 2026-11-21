package com.aidept.ops.config;

import com.aidept.ops.common.AttachmentBizType;
import com.aidept.ops.common.PromoVideoType;
import com.aidept.ops.common.SystemStatus;
import com.aidept.ops.entity.ManagedSystem;
import com.aidept.ops.entity.ServerDeployment;
import com.aidept.ops.entity.SystemCategory;
import com.aidept.ops.repository.ManagedSystemRepository;
import com.aidept.ops.repository.SystemCategoryRepository;
import com.aidept.ops.service.FileStorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Component
public class SeedDataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SeedDataInitializer.class);

    private final SystemCategoryRepository categoryRepository;
    private final ManagedSystemRepository systemRepository;
    private final FileStorageService fileStorageService;
    private final TransactionTemplate transactionTemplate;
    private final boolean seedEnabled;

    public SeedDataInitializer(SystemCategoryRepository categoryRepository,
                               ManagedSystemRepository systemRepository,
                               FileStorageService fileStorageService,
                               TransactionTemplate transactionTemplate,
                               @Value("${app.seed.enabled:true}") boolean seedEnabled) {
        this.categoryRepository = categoryRepository;
        this.systemRepository = systemRepository;
        this.fileStorageService = fileStorageService;
        this.transactionTemplate = transactionTemplate;
        this.seedEnabled = seedEnabled;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!seedEnabled) {
            return;
        }
        seedIfEmpty();
    }

    public void seedIfEmpty() {
        transactionTemplate.executeWithoutResult(status -> doSeedIfEmpty());
    }

    private void doSeedIfEmpty() {
        if (categoryRepository.count() > 0) {
            return;
        }
        log.info("Initializing AI department demo categories and managed systems...");

        SystemCategory llmCat = createCategory("大模型与智能体", "LLM_AGENT", "面向部门内部与业务线的大模型问答、RAG与智能体平台", 10);
        SystemCategory cvCat = createCategory("视觉与算法服务", "VISION_ALGO", "工业视觉检测、图像识别与GPU推理引擎服务", 20);
        SystemCategory dataCat = createCategory("数据与知识平台", "DATA_KNOWLEDGE", "多模态数据集标注、清洗、向量库与知识图谱底座", 30);
        SystemCategory toolCat = createCategory("内部效能工具", "INTERNAL_TOOLS", "模型网关、评测基准及部门研发运维支撑平台", 40);

        // 1. RAG Knowledge QA Platform
        ManagedSystem rag = createSystem(
                llmCat, "AI-RAG-01", "企业级知识库问答平台", SystemStatus.RUNNING,
                "聚合部门研发规范、项目文档与运维手册的多模型 RAG 问答工作台。",
                "支持 PDF/Word/Markdown/Confluence 文档自动解析与语义切片，结合稠密向量与 BM25 混合召回及 Rerank 重排，提供来源引用高亮与多模型路由能力，服务人工智能事业部 180+ 研发与交付人员日常检索。",
                PromoVideoType.LINK, "https://intranet.aidept.local/media/rag-platform-overview.mp4",
                "陈思远", "chensiyuan@aidept.local", "林泽宇", "linzeyu@aidept.local",
                "https://rag.aidept.local", "https://git.aidept.local/ai-dept/rag-hub",
                List.of(
                        deployment("生产环境", "10.20.11.15", "8080, 9000", "32C 128G / 2xA100 80G / Ubuntu 22.04",
                                "/opt/aidept/rag-hub", "docker compose -f docker-compose.prod.yml up -d",
                                "日志路径 /data/logs/rag-hub；依赖 Milvus 2.4 (10.20.11.18:19530) 与 Redis 7。", 10),
                        deployment("测试环境", "10.20.12.21", "8080", "16C 64G / 1xL40S / Ubuntu 22.04",
                                "/opt/aidept/rag-hub-staging", "systemctl restart rag-hub-staging",
                                "每日 03:00 自动同步脱敏测试文档库。", 20)
                )
        );
        attachArchitectureSvg(rag, "企业级知识库问答平台-系统架构图.svg", "企业级知识库问答平台（AI-RAG-01）",
                "Web 工作台 / 企微机器人", "API 网关 + 文档解析与切片服务", "Milvus 向量库 + ES 全文索引", "vLLM 推理集群 (2xA100)");
        attachMinimalPptx(rag, "企业级知识库问答平台-季度汇报.pptx", "企业级知识库问答平台（AI-RAG-01）", "人工智能事业部 · 长期运维与项目交接汇报材料");

        // 2. Industrial Vision Inspection Platform
        ManagedSystem vision = createSystem(
                cvCat, "AI-CV-02", "工业视觉质检推理平台", SystemStatus.RUNNING,
                "产线实时缺陷检测、模型热更新与边缘节点统一调度平台。",
                "接入 6 条产线高清工业相机视频流，基于 TensorRT 加速的缺陷检测与分割模型实现毫秒级异常告警与良率统计，支持边缘盒子版本灰度和误报样本自动回流。",
                PromoVideoType.LINK, "https://intranet.aidept.local/media/vision-qc-demo.mp4",
                "周佳宁", "zhoujianing@aidept.local", "王建国", "wangjianguo@aidept.local",
                "https://vision-qc.aidept.local", "https://git.aidept.local/ai-dept/vision-qc",
                List.of(
                        deployment("生产环境", "10.20.21.30", "8443, 1883", "32C 128G / 4xL40S / Rocky Linux 9",
                                "/srv/vision-qc/current", "supervisorctl restart vision-qc:*",
                                "MQTT Broker 端口 1883 对接边缘工控机；模型权重存放于 /data/models/vision。", 10),
                        deployment("预发环境", "10.20.22.31", "8443", "16C 64G / 1xRTX4090 / Rocky Linux 9",
                                "/srv/vision-qc-pre", "docker compose up -d",
                                "用于新版本 TensorRT 引擎精度回归验证。", 20)
                )
        );
        attachArchitectureSvg(vision, "工业视觉质检平台-部署架构图.svg", "工业视觉质检推理平台（AI-CV-02）",
                "工业相机 RTSP / MQTT 边缘盒子", "流媒体接入与预处理集群", "TensorRT GPU 推理引擎 (4xL40S)", "质检看板 + 样本回流存储");
        attachMinimalPptx(vision, "工业视觉质检平台-项目验收汇报.pptx", "工业视觉质检推理平台（AI-CV-02）", "产线部署拓扑、SLA 指标与运维交接说明");

        // 3. AI Training Data Governance Platform
        ManagedSystem dataPlatform = createSystem(
                dataCat, "AI-DATA-03", "AI 训练数据标注与治理平台", SystemStatus.MAINTENANCE,
                "支持文本、图像、语音多模态数据清洗、协同标注与版本快照管理。",
                "提供任务分派、多人交叉质检、AI 辅助预标注及数据集血缘追踪能力，统一产出 Parquet/JSONL 训练语料包并与训练集群对象存储对接。当前正在进行存储扩容维护。",
                PromoVideoType.NONE, null,
                "赵文博", "zhaowenbo@aidept.local", "孙晓峰", "sunxiaofeng@aidept.local",
                "https://dataset.aidept.local", "https://git.aidept.local/ai-dept/data-studio",
                List.of(
                        deployment("生产环境", "10.20.31.40", "8088", "24C 96G / 4TB NVMe / Ubuntu 22.04",
                                "/opt/data-studio/app", "nohup java -Xms4g -Xmx8g -jar data-studio.jar > /var/log/data-studio.log 2>&1 &",
                                "每周日 02:00 定时备份元数据至 10.20.31.99:/backup/data-studio。", 10)
                )
        );
        attachArchitectureSvg(dataPlatform, "AI数据治理平台-数据流架构图.svg", "AI 训练数据标注与治理平台（AI-DATA-03）",
                "协同标注工作台 / 质检端", "任务编排与预标注调度服务", "PostgreSQL 元数据 + Ceph 对象存储", "训练集群语料导出通道");
        attachMinimalPptx(dataPlatform, "AI数据治理平台-架构与运维手册.pptx", "AI 训练数据标注与治理平台（AI-DATA-03）", "多模态标注流程与存储扩容规划");

        // 4. Model Gateway & Evaluation Hub
        ManagedSystem gateway = createSystem(
                toolCat, "AI-GW-04", "模型服务网关与评测中心", SystemStatus.RUNNING,
                "统一聚合内网开源与商用大模型 API，提供配额限流、审计与自动化评测。",
                "兼容 OpenAI API 协议，统一纳管部门内部部署的 Qwen、DeepSeek 及视觉模型实例，提供 Token 计量、故障自动熔断降级、Prompt 回归评测集定时跑批与指标对比报告。",
                PromoVideoType.LINK, "https://intranet.aidept.local/media/model-gateway-walkthrough.mp4",
                "刘欣然", "liuxinran@aidept.local", "林泽宇", "linzeyu@aidept.local",
                "https://llm-gw.aidept.local", "https://git.aidept.local/ai-dept/model-gateway",
                List.of(
                        deployment("生产环境", "10.20.41.10", "8000, 8001", "16C 32G / 200G SSD / Ubuntu 22.04",
                                "/opt/model-gateway", "systemctl start model-gateway.service",
                                "8000 为网关转发口，8001 为评测管理后台；Nginx 反向代理证书每年 10 月续期。", 10),
                        deployment("开发环境", "10.20.42.10", "8000", "8C 16G / 100G SSD / Ubuntu 22.04",
                                "/opt/model-gateway-dev", "docker compose up -d",
                                "联调新接入模型适配器专用环境。", 20)
                )
        );
        attachArchitectureSvg(gateway, "模型服务网关-高可用架构图.svg", "模型服务网关与评测中心（AI-GW-04）",
                "业务应用 / 智能体客户端", "统一 API 网关 (鉴权/限流/熔断)", "多模型路由池 (Qwen / DeepSeek / VL)", "Token 审计 + 自动化评测引擎");
        attachMinimalPptx(gateway, "模型服务网关与评测中心-宣讲PPT.pptx", "模型服务网关与评测中心（AI-GW-04）", "统一模型接入标准、路由策略与日常排障指南");

        log.info("Demo seed data initialized: 4 categories, 4 managed systems.");
    }

    private SystemCategory createCategory(String name, String code, String description, int sortOrder) {
        SystemCategory cat = new SystemCategory();
        cat.setName(name);
        cat.setCode(code);
        cat.setDescription(description);
        cat.setSortOrder(sortOrder);
        return categoryRepository.save(cat);
    }

    private ManagedSystem createSystem(SystemCategory category,
                                       String code,
                                       String name,
                                       SystemStatus status,
                                       String summary,
                                       String description,
                                       PromoVideoType videoType,
                                       String videoUrl,
                                       String devOwner,
                                       String devContact,
                                       String opsOwner,
                                       String opsContact,
                                       String accessUrl,
                                       String repoUrl,
                                       List<ServerDeployment> deployments) {
        ManagedSystem sys = new ManagedSystem();
        sys.setCategory(category);
        sys.setSystemCode(code);
        sys.setName(name);
        sys.setStatus(status);
        sys.setSummary(summary);
        sys.setDescription(description);
        sys.setPromoVideoType(videoType);
        sys.setPromoVideoUrl(videoUrl);
        sys.setDevOwner(devOwner);
        sys.setDevOwnerContact(devContact);
        sys.setOpsOwner(opsOwner);
        sys.setOpsOwnerContact(opsContact);
        sys.setAccessUrl(accessUrl);
        sys.setRepoUrl(repoUrl);
        for (ServerDeployment d : deployments) {
            sys.addDeployment(d);
        }
        return systemRepository.save(sys);
    }

    private ServerDeployment deployment(String envName,
                                        String ip,
                                        String port,
                                        String spec,
                                        String deployPath,
                                        String startCmd,
                                        String notes,
                                        int sortOrder) {
        ServerDeployment d = new ServerDeployment();
        d.setEnvName(envName);
        d.setServerIp(ip);
        d.setServerPort(port);
        d.setServerSpec(spec);
        d.setDeployPath(deployPath);
        d.setStartCommand(startCmd);
        d.setDeployNotes(notes);
        d.setSortOrder(sortOrder);
        return d;
    }

    private void attachArchitectureSvg(ManagedSystem system,
                                       String filename,
                                       String title,
                                       String layer1,
                                       String layer2,
                                       String layer3,
                                       String layer4) {
        String svg = """
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 920 460" width="920" height="460">
                  <defs>
                    <marker id="arrow" viewBox="0 0 10 10" refX="8" refY="5" markerWidth="7" markerHeight="7" orient="auto">
                      <path d="M 0 1 L 10 5 L 0 9 z" fill="#1D5BFF"/>
                    </marker>
                  </defs>
                  <rect width="920" height="460" fill="#F8FAFC"/>
                  <rect x="20" y="20" width="880" height="420" rx="10" fill="#FFFFFF" stroke="#DCE2EA" stroke-width="1.5"/>
                  <rect x="20" y="20" width="880" height="56" rx="10" fill="#142030"/>
                  <text x="46" y="54" fill="#FFFFFF" font-family="PingFang SC, Microsoft YaHei, sans-serif" font-size="18" font-weight="600">%s</text>
                  <text x="872" y="53" text-anchor="end" fill="#94A3B8" font-family="monospace" font-size="12">AI DEPT ARCHITECTURE BLUEPRINT</text>

                  <rect x="64" y="106" width="792" height="60" rx="8" fill="#EFF6FF" stroke="#1D5BFF" stroke-width="1.5"/>
                  <text x="88" y="142" fill="#142030" font-family="PingFang SC, Microsoft YaHei, sans-serif" font-size="15" font-weight="600">接入层 · %s</text>

                  <line x1="460" y1="166" x2="460" y2="196" stroke="#1D5BFF" stroke-width="2" marker-end="url(#arrow)"/>

                  <rect x="64" y="200" width="792" height="60" rx="8" fill="#F8FAFC" stroke="#94A3B8" stroke-width="1.5"/>
                  <text x="88" y="236" fill="#142030" font-family="PingFang SC, Microsoft YaHei, sans-serif" font-size="15" font-weight="600">服务层 · %s</text>

                  <line x1="460" y1="260" x2="460" y2="290" stroke="#1D5BFF" stroke-width="2" marker-end="url(#arrow)"/>

                  <rect x="64" y="294" width="380" height="106" rx="8" fill="#F0FDF4" stroke="#15803D" stroke-width="1.5"/>
                  <text x="88" y="330" fill="#15803D" font-family="PingFang SC, Microsoft YaHei, sans-serif" font-size="13" font-weight="600">数据与存储</text>
                  <text x="88" y="362" fill="#142030" font-family="PingFang SC, Microsoft YaHei, sans-serif" font-size="14">%s</text>

                  <rect x="476" y="294" width="380" height="106" rx="8" fill="#FFFBEB" stroke="#B45309" stroke-width="1.5"/>
                  <text x="500" y="330" fill="#B45309" font-family="PingFang SC, Microsoft YaHei, sans-serif" font-size="13" font-weight="600">算力与底座</text>
                  <text x="500" y="362" fill="#142030" font-family="PingFang SC, Microsoft YaHei, sans-serif" font-size="14">%s</text>
                </svg>
                """.formatted(escapeXml(title), escapeXml(layer1), escapeXml(layer2), escapeXml(layer3), escapeXml(layer4));

        fileStorageService.storeBytes(
                svg.getBytes(StandardCharsets.UTF_8),
                filename,
                "image/svg+xml",
                AttachmentBizType.ARCHITECTURE,
                system
        );
    }

    private void attachMinimalPptx(ManagedSystem system, String filename, String title, String subtitle) {
        byte[] pptxBytes = buildValidPptx(title, subtitle);
        fileStorageService.storeBytes(
                pptxBytes,
                filename,
                "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                AttachmentBizType.PPT,
                system
        );
    }

    private byte[] buildValidPptx(String title, String subtitle) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
             ZipOutputStream zos = new ZipOutputStream(baos, StandardCharsets.UTF_8)) {

            writeEntry(zos, "[Content_Types].xml", """
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                      <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                      <Default Extension="xml" ContentType="application/xml"/>
                      <Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>
                      <Override PartName="/ppt/slides/slide1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slide+xml"/>
                    </Types>
                    """);

            writeEntry(zos, "_rels/.rels", """
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                      <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/>
                    </Relationships>
                    """);

            writeEntry(zos, "ppt/presentation.xml", """
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <p:presentation xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
                                    xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
                                    xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
                      <p:sldIdLst>
                        <p:sldId id="256" r:id="rId1"/>
                      </p:sldIdLst>
                      <p:sldSz cx="9144000" cy="5143500" type="screen16x9"/>
                      <p:notesSz cx="6858000" cy="9144000"/>
                    </p:presentation>
                    """);

            writeEntry(zos, "ppt/_rels/presentation.xml.rels", """
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                      <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="slides/slide1.xml"/>
                    </Relationships>
                    """);

            writeEntry(zos, "ppt/slides/slide1.xml", """
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
                           xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
                      <p:cSld>
                        <p:spTree>
                          <p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>
                          <p:grpSpPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="0" cy="0"/><a:chOff x="0" y="0"/><a:chExt cx="0" cy="0"/></a:xfrm></p:grpSpPr>
                          <p:sp>
                            <p:nvSpPr><p:cNvPr id="2" name="Title"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr>
                            <p:spPr><a:xfrm><a:off x="685800" y="1371600"/><a:ext cx="7772400" cy="1143000"/></a:xfrm></p:spPr>
                            <p:txBody>
                              <a:bodyPr/>
                              <a:lstStyle/>
                              <a:p><a:r><a:rPr lang="zh-CN" sz="3200" b="1"/><a:t>%s</a:t></a:r></a:p>
                              <a:p><a:r><a:rPr lang="zh-CN" sz="1800"/><a:t>%s</a:t></a:r></a:p>
                            </p:txBody>
                          </p:sp>
                        </p:spTree>
                      </p:cSld>
                    </p:sld>
                    """.formatted(escapeXml(title), escapeXml(subtitle)));

            zos.finish();
            return baos.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to build sample PPTX", ex);
        }
    }

    private void writeEntry(ZipOutputStream zos, String name, String content) throws IOException {
        zos.putNextEntry(new ZipEntry(name));
        zos.write(content.trim().getBytes(StandardCharsets.UTF_8));
        zos.closeEntry();
    }

    private String escapeXml(String input) {
        return input.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
