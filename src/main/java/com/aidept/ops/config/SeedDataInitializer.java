package com.aidept.ops.config;

import com.aidept.ops.common.AttachmentBizType;
import com.aidept.ops.common.PromoVideoType;
import com.aidept.ops.common.SystemStatus;
import com.aidept.ops.common.UserRole;
import com.aidept.ops.entity.ManagedSystem;
import com.aidept.ops.entity.ServerDeployment;
import com.aidept.ops.entity.SysUser;
import com.aidept.ops.entity.SystemCategory;
import com.aidept.ops.repository.ManagedSystemRepository;
import com.aidept.ops.repository.SysUserRepository;
import com.aidept.ops.repository.SystemCategoryRepository;
import com.aidept.ops.service.FileStorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Component
public class SeedDataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SeedDataInitializer.class);

    private final SystemCategoryRepository categoryRepository;
    private final ManagedSystemRepository systemRepository;
    private final SysUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final FileStorageService fileStorageService;
    private final TransactionTemplate transactionTemplate;
    private final boolean seedEnabled;

    public SeedDataInitializer(SystemCategoryRepository categoryRepository,
                               ManagedSystemRepository systemRepository,
                               SysUserRepository userRepository,
                               PasswordEncoder passwordEncoder,
                               FileStorageService fileStorageService,
                               TransactionTemplate transactionTemplate,
                               @Value("${app.seed.enabled:true}") boolean seedEnabled) {
        this.categoryRepository = categoryRepository;
        this.systemRepository = systemRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.fileStorageService = fileStorageService;
        this.transactionTemplate = transactionTemplate;
        this.seedEnabled = seedEnabled;
    }

    @Override
    public void run(ApplicationArguments args) {
        transactionTemplate.executeWithoutResult(status -> {
            seedDefaultUsersIfEmpty();
            if (seedEnabled) {
                doSeedIfEmpty();
            }
        });
    }

    public void seedIfEmpty() {
        transactionTemplate.executeWithoutResult(status -> {
            seedDefaultUsersIfEmpty();
            doSeedIfEmpty();
        });
    }

    private void seedDefaultUsersIfEmpty() {
        if (userRepository.count() > 0) {
            return;
        }
        createSeedUser("boss", "Boss@2026", "事业部负责人（Boss）", UserRole.BOSS);
        createSeedUser("admin", "Admin@2026", "运维管理员", UserRole.ADMIN);
        createSeedUser("staff", "Staff@2026", "部门员工", UserRole.STAFF);
        log.info("Default accounts initialized: boss / admin / staff.");
    }

    private void createSeedUser(String username, String rawPassword, String displayName, UserRole role) {
        SysUser user = new SysUser();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setDisplayName(displayName);
        user.setRole(role);
        user.setEnabled(Boolean.TRUE);
        userRepository.save(user);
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
                "陈思远", "chensiyuan@aidept.local", "林泽宇", "linzeyu@aidept.local",
                List.of(
                        deployment("生产环境", "10.20.11.15", "8080, 9000", "32C 128G / 2xA100 80G / Ubuntu 22.04",
                                "/opt/aidept/rag-hub", "docker compose -f docker-compose.prod.yml up -d",
                                "日志路径 /data/logs/rag-hub；依赖 Milvus 2.4 (10.20.11.18:19530) 与 Redis 7。", 10),
                        deployment("测试环境", "10.20.12.21", "8080", "16C 64G / 1xL40S / Ubuntu 22.04",
                                "/opt/aidept/rag-hub-staging", "systemctl restart rag-hub-staging",
                                "每日 03:00 自动同步脱敏测试文档库。", 20)
                )
        );
        attachClasspathVideo(rag, "seed-media/ai-rag-01.mp4", "企业级知识库问答平台-宣传演示视频.mp4");
        attachArchitectureSvg(rag, "企业级知识库问答平台-系统架构图.svg", "企业级知识库问答平台（AI-RAG-01）",
                "Web 工作台 / 企微机器人", "API 网关 + 文档解析与切片服务", "Milvus 向量库 + ES 全文索引", "vLLM 推理集群 (2xA100)");
        attachMultiSlidePptx(rag, "企业级知识库问答平台-季度业务汇报.pptx", List.of(
                new SlideData("企业级知识库问答平台（AI-RAG-01）", "人工智能事业部 · 季度业务成果汇报\n核心定位：部门内部研发规范、项目文档与运维手册统一问答入口"),
                new SlideData("核心指标与建设成果", "• 已接入部门文档 12,400+ 份，覆盖研发/测试/交付全链路\n• 混合检索 + Rerank 重排后 Top-3 命中率提升至 91.4%\n• 服务 180+ 内部技术人员，日均问答 1,600+ 次")
        ));
        attachMultiSlidePptx(rag, "企业级知识库问答平台-运维交接手册.pptx", List.of(
                new SlideData("AI-RAG-01 架构与运维交接手册", "开发负责人：陈思远  |  运维负责人：林泽宇\n生产节点：10.20.11.15 (2xA100 80G)  |  测试节点：10.20.12.21"),
                new SlideData("日常巡检与启停规范", "• 部署路径：/opt/aidept/rag-hub\n• 启动命令：docker compose -f docker-compose.prod.yml up -d\n• 依赖检查：Milvus 2.4 (10.20.11.18:19530) 与 Redis 7 健康状态")
        ));

        // 2. Industrial Vision Inspection Platform
        ManagedSystem vision = createSystem(
                cvCat, "AI-CV-02", "工业视觉质检推理平台", SystemStatus.RUNNING,
                "产线实时缺陷检测、模型热更新与边缘节点统一调度平台。",
                "接入 6 条产线高清工业相机视频流，基于 TensorRT 加速的缺陷检测与分割模型实现毫秒级异常告警与良率统计，支持边缘盒子版本灰度和误报样本自动回流。",
                "周佳宁", "zhoujianing@aidept.local", "王建国", "wangjianguo@aidept.local",
                List.of(
                        deployment("生产环境", "10.20.21.30", "8443, 1883", "32C 128G / 4xL40S / Rocky Linux 9",
                                "/srv/vision-qc/current", "supervisorctl restart vision-qc:*",
                                "MQTT Broker 端口 1883 对接边缘工控机；模型权重存放于 /data/models/vision。", 10),
                        deployment("预发环境", "10.20.22.31", "8443", "16C 64G / 1xRTX4090 / Rocky Linux 9",
                                "/srv/vision-qc-pre", "docker compose up -d",
                                "用于新版本 TensorRT 引擎精度回归验证。", 20)
                )
        );
        attachClasspathVideo(vision, "seed-media/ai-cv-02.mp4", "工业视觉质检推理平台-产线演示视频.mp4");
        attachArchitectureSvg(vision, "工业视觉质检平台-部署架构图.svg", "工业视觉质检推理平台（AI-CV-02）",
                "工业相机 RTSP / MQTT 边缘盒子", "流媒体接入与预处理集群", "TensorRT GPU 推理引擎 (4xL40S)", "质检看板 + 样本回流存储");
        attachMultiSlidePptx(vision, "工业视觉质检平台-项目验收汇报.pptx", List.of(
                new SlideData("工业视觉质检推理平台（AI-CV-02）", "人工智能事业部 · 项目验收与产线落地汇报\n覆盖 6 条产线毫秒级实时缺陷检测与良率看板"),
                new SlideData("性能基准与业务价值", "• 单帧推理时延 < 18ms（TensorRT FP16 4xL40S 加速）\n• 漏检率 < 0.2%，支持边缘工控机断网本地缓存续传\n• 误报样本自动回流训练集，周度闭环迭代")
        ));
        attachMultiSlidePptx(vision, "工业视觉质检平台-部署运维指南.pptx", List.of(
                new SlideData("AI-CV-02 部署拓扑与交接文档", "开发负责人：周佳宁  |  运维负责人：王建国\n生产集群：10.20.21.30 (8443 / 1883)  |  预发：10.20.22.31"),
                new SlideData("权重更新与应急重启流程", "• 部署路径：/srv/vision-qc/current\n• 重启命令：supervisorctl restart vision-qc:*\n• 模型目录：/data/models/vision（热更新前须先在预发环境回归）")
        ));

        // 3. AI Training Data Governance Platform
        ManagedSystem dataPlatform = createSystem(
                dataCat, "AI-DATA-03", "AI 训练数据标注与治理平台", SystemStatus.MAINTENANCE,
                "支持文本、图像、语音多模态数据清洗、协同标注与版本快照管理。",
                "提供任务分派、多人交叉质检、AI 辅助预标注及数据集血缘追踪能力，统一产出 Parquet/JSONL 训练语料包并与训练集群对象存储对接。当前正在进行存储扩容维护。",
                "赵文博", "zhaowenbo@aidept.local", "孙晓峰", "sunxiaofeng@aidept.local",
                List.of(
                        deployment("生产环境", "10.20.31.40", "8088", "24C 96G / 4TB NVMe / Ubuntu 22.04",
                                "/opt/data-studio/app", "nohup java -Xms4g -Xmx8g -jar data-studio.jar > /var/log/data-studio.log 2>&1 &",
                                "每周日 02:00 定时备份元数据至 10.20.31.99:/backup/data-studio。", 10)
                )
        );
        attachClasspathVideo(dataPlatform, "seed-media/ai-data-03.mp4", "AI训练数据标注与治理平台-功能宣介视频.mp4");
        attachArchitectureSvg(dataPlatform, "AI数据治理平台-数据流架构图.svg", "AI 训练数据标注与治理平台（AI-DATA-03）",
                "协同标注工作台 / 质检端", "任务编排与预标注调度服务", "PostgreSQL 元数据 + Ceph 对象存储", "训练集群语料导出通道");
        attachMultiSlidePptx(dataPlatform, "AI数据治理平台-年度规划汇报.pptx", List.of(
                new SlideData("AI 训练数据标注与治理平台（AI-DATA-03）", "人工智能事业部 · 多模态数据资产治理汇报\n统一文本、图像、语音标注、质检与版本血缘管理"),
                new SlideData("数据治理能力与扩容计划", "• 已沉淀高质量版本化数据集 480+ 份，支持一键导出 Parquet/JSONL\n• AI 预标注辅助使人工标注人效提升约 2.6 倍\n• 本期维护窗口完成 Ceph 对象存储扩容至 120TB")
        ));
        attachMultiSlidePptx(dataPlatform, "AI数据治理平台-运维备份手册.pptx", List.of(
                new SlideData("AI-DATA-03 运维与备份交接手册", "开发负责人：赵文博  |  运维负责人：孙晓峰\n生产节点：10.20.31.40:8088 (24C 96G / 4TB NVMe)"),
                new SlideData("服务启停与定期备份策略", "• 部署路径：/opt/data-studio/app\n• 启动命令：nohup java -Xms4g -Xmx8g -jar data-studio.jar > /var/log/data-studio.log 2>&1 &\n• 定时备份：每周日 02:00 同步元数据至 10.20.31.99:/backup/data-studio")
        ));

        // 4. Model Gateway & Evaluation Hub
        ManagedSystem gateway = createSystem(
                toolCat, "AI-GW-04", "模型服务网关与评测中心", SystemStatus.RUNNING,
                "统一聚合内网开源与商用大模型 API，提供配额限流、审计与自动化评测。",
                "兼容 OpenAI API 协议，统一纳管部门内部部署的 Qwen、DeepSeek 及视觉模型实例，提供 Token 计量、故障自动熔断降级、Prompt 回归评测集定时跑批与指标对比报告。",
                "刘欣然", "liuxinran@aidept.local", "林泽宇", "linzeyu@aidept.local",
                List.of(
                        deployment("生产环境", "10.20.41.10", "8000, 8001", "16C 32G / 200G SSD / Ubuntu 22.04",
                                "/opt/model-gateway", "systemctl start model-gateway.service",
                                "8000 为网关转发口，8001 为评测管理后台；Nginx 反向代理证书每年 10 月续期。", 10),
                        deployment("开发环境", "10.20.42.10", "8000", "8C 16G / 100G SSD / Ubuntu 22.04",
                                "/opt/model-gateway-dev", "docker compose up -d",
                                "联调新接入模型适配器专用环境。", 20)
                )
        );
        attachClasspathVideo(gateway, "seed-media/ai-gw-04.mp4", "模型服务网关与评测中心-平台演示视频.mp4");
        attachArchitectureSvg(gateway, "模型服务网关-高可用架构图.svg", "模型服务网关与评测中心（AI-GW-04）",
                "业务应用 / 智能体客户端", "统一 API 网关 (鉴权/限流/熔断)", "多模型路由池 (Qwen / DeepSeek / VL)", "Token 审计 + 自动化评测引擎");
        attachMultiSlidePptx(gateway, "模型服务网关与评测中心-架构宣讲PPT.pptx", List.of(
                new SlideData("模型服务网关与评测中心（AI-GW-04）", "人工智能事业部 · 统一大模型接入与评测基础设施宣讲\n一套 OpenAI 兼容协议接入全事业部模型资产"),
                new SlideData("网关路由与评测体系", "• 统一纳管 14 个内网开源与多模态推理实例，支持权重灰度与熔断切换\n• 细粒度项目级 Token 配额与成本分摊审计\n• 内置 8 套部门评测基准集，新模型上线前自动生成回归对比报告")
        ));
        attachMultiSlidePptx(gateway, "模型服务网关与评测中心-故障排障手册.pptx", List.of(
                new SlideData("AI-GW-04 日常运维与故障排障手册", "开发负责人：刘欣然  |  运维负责人：林泽宇\n生产：10.20.41.10 (8000/8001)  |  开发：10.20.42.10 (8000)"),
                new SlideData("高频排障与续期清单", "• 启动方式：systemctl start model-gateway.service（路径 /opt/model-gateway）\n• 下游推理超时自动熔断阈值 30s，可在管理后台 8001 实时摘除异常节点\n• 每年 10 月需续期内网 Nginx 反向代理证书")
        ));

        log.info("Demo seed data initialized: 4 categories, 4 managed systems (each with 1 MP4 video, 2 PPTX, 1 SVG architecture diagram).");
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
                                       String devOwner,
                                       String devContact,
                                       String opsOwner,
                                       String opsContact,
                                       List<ServerDeployment> deployments) {
        ManagedSystem sys = new ManagedSystem();
        sys.setCategory(category);
        sys.setSystemCode(code);
        sys.setName(name);
        sys.setStatus(status);
        sys.setSummary(summary);
        sys.setDescription(description);
        sys.setPromoVideoType(PromoVideoType.UPLOAD);
        sys.setPromoVideoUrl(null);
        sys.setDevOwner(devOwner);
        sys.setDevOwnerContact(devContact);
        sys.setOpsOwner(opsOwner);
        sys.setOpsOwnerContact(opsContact);
        sys.setAccessUrl(null);
        sys.setRepoUrl(null);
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

    private void attachClasspathVideo(ManagedSystem system, String resourcePath, String originalFilename) {
        ClassPathResource resource = new ClassPathResource(resourcePath);
        try (InputStream in = resource.getInputStream()) {
            byte[] bytes = in.readAllBytes();
            fileStorageService.storeBytes(bytes, originalFilename, "video/mp4", AttachmentBizType.PROMO_VIDEO, system);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to load bundled seed video: " + resourcePath, ex);
        }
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

    private void attachMultiSlidePptx(ManagedSystem system, String filename, List<SlideData> slides) {
        byte[] pptxBytes = buildValidMultiSlidePptx(slides);
        fileStorageService.storeBytes(
                pptxBytes,
                filename,
                "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                AttachmentBizType.PPT,
                system
        );
    }

    private byte[] buildValidMultiSlidePptx(List<SlideData> slides) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
             ZipOutputStream zos = new ZipOutputStream(baos, StandardCharsets.UTF_8)) {

            StringBuilder contentTypes = new StringBuilder("""
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                      <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                      <Default Extension="xml" ContentType="application/xml"/>
                      <Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>
                    """);
            StringBuilder sldIdLst = new StringBuilder();
            StringBuilder presRels = new StringBuilder("""
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                    """);

            for (int i = 0; i < slides.size(); i++) {
                int idx = i + 1;
                contentTypes.append("  <Override PartName=\"/ppt/slides/slide")
                        .append(idx)
                        .append(".xml\" ContentType=\"application/vnd.openxmlformats-officedocument.presentationml.slide+xml\"/>\n");
                sldIdLst.append("    <p:sldId id=\"").append(255 + idx).append("\" r:id=\"rId").append(idx).append("\"/>\n");
                presRels.append("  <Relationship Id=\"rId").append(idx)
                        .append("\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide\" Target=\"slides/slide")
                        .append(idx).append(".xml\"/>\n");
            }
            contentTypes.append("</Types>");
            presRels.append("</Relationships>");

            writeEntry(zos, "[Content_Types].xml", contentTypes.toString());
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
                    %s  </p:sldIdLst>
                      <p:sldSz cx="9144000" cy="5143500" type="screen16x9"/>
                      <p:notesSz cx="6858000" cy="9144000"/>
                    </p:presentation>
                    """.formatted(sldIdLst.toString()));
            writeEntry(zos, "ppt/_rels/presentation.xml.rels", presRels.toString());

            for (int i = 0; i < slides.size(); i++) {
                SlideData slide = slides.get(i);
                StringBuilder bodyParagraphs = new StringBuilder();
                for (String line : slide.body().split("\n")) {
                    bodyParagraphs.append("<a:p><a:r><a:rPr lang=\"zh-CN\" sz=\"1800\"/><a:t>")
                            .append(escapeXml(line))
                            .append("</a:t></a:r></a:p>\n");
                }
                String slideXml = """
                        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                        <p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
                               xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
                          <p:cSld>
                            <p:spTree>
                              <p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>
                              <p:grpSpPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="0" cy="0"/><a:chOff x="0" y="0"/><a:chExt cx="0" cy="0"/></a:xfrm></p:grpSpPr>
                              <p:sp>
                                <p:nvSpPr><p:cNvPr id="2" name="Title"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr>
                                <p:spPr><a:xfrm><a:off x="571500" y="548640"/><a:ext cx="8001000" cy="822960"/></a:xfrm></p:spPr>
                                <p:txBody>
                                  <a:bodyPr/>
                                  <a:lstStyle/>
                                  <a:p><a:r><a:rPr lang="zh-CN" sz="2800" b="1"/><a:t>%s</a:t></a:r></a:p>
                                </p:txBody>
                              </p:sp>
                              <p:sp>
                                <p:nvSpPr><p:cNvPr id="3" name="Body"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr>
                                <p:spPr><a:xfrm><a:off x="571500" y="1554480"/><a:ext cx="8001000" cy="2926080"/></a:xfrm></p:spPr>
                                <p:txBody>
                                  <a:bodyPr wrap="square"/>
                                  <a:lstStyle/>
                                  %s
                                </p:txBody>
                              </p:sp>
                            </p:spTree>
                          </p:cSld>
                        </p:sld>
                        """.formatted(escapeXml(slide.title()), bodyParagraphs.toString());
                writeEntry(zos, "ppt/slides/slide" + (i + 1) + ".xml", slideXml);
            }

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

    private record SlideData(String title, String body) {
    }
}
