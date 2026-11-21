# 部门运维系统管理平台设计文档（T-13）

**日期**：2026-11-21  
**所属项目**：人工智能事业部 · 部门运维系统管理平台开发（任务编号 T-13）  
**状态**：待确认

---

## 1. 背景、目标与范围

### 1.1 意图与解决的问题
人工智能事业部存在多个长期运行的已开发系统，当前各系统的功能说明、汇报 PPT、宣传视频、架构图、服务器配置与部署方式分散在不同人员或沟通记录中。本平台用于将这些运维与交接资料集中存档、按分类结构化检索和独立维护，让部门技术人员在日常运维排查与项目交接时能快速定位所需信息。

### 1.2 用户与使用场景
- **目标用户**：部门内部开发工程师与运维工程师。
- **核心场景**：日常运维查询（查 IP、部署路径、启停命令、负责人）、项目交接资料查阅（看架构图、播宣传视频、下汇报 PPT）、新系统上线归档与旧系统信息变更维护。
- **部署与验收前提**：部署于部门内网环境；当前优先满足**开箱即用、零外部依赖一键启动验收**（只需 Java 17 即可运行），同时保留平滑切换至部门内网 MySQL 8 的能力。

### 1.3 目标（Goals）
1. 基于 **Java 17 + Spring Boot** 实现可独立运行的后端服务。
2. 完整支持任务书要求的全部 9 类信息录入、编辑、查看与删除：系统名称、功能描述、宣传视频（上传文件或填链接）、汇报 PPT（上传）、架构图（上传）、服务器信息（IP、环境、配置等）、部署信息（部署路径、启动方式等）、开发负责人、运维负责人。
3. 支持**按系统分类浏览**、关键词/状态检索及系统分类维护。
4. 提供内网离线可用的现代 Web 界面，并同步提供 OpenAPI/Swagger 在线文档与 API 调用示例文件。
5. 首次空库启动自动初始化贴合人工智能事业部业务的预置演示数据与示例附件，打开页面即可直观体验与验收。
6. 交付齐备的两份规范文档：《系统部署和运行说明文档》和《数据库设计说明文档（含 ER 图与表结构清单）》。

### 1.4 非目标（Non-Goals）
- 不实现复杂登录鉴权、RBAC 角色权限控制或审批流（任务书明确默认内网使用者均有基本访问权限）。
- 不实现在线监控告警、SSH 终端或自动化发布流水线（平台定位为运维档案与交接管理）。
- 不引入外部对象存储（MinIO/OSS），文件统一落盘至本地可配置目录（预留存储服务接口便于后续扩展）。
- 不依赖外网 CDN 加载字体、图标或脚本，确保纯内网断网环境无报错。

### 1.5 避免踩坑（Anti-Goals）
- 不将服务器和部署信息拼成单一纯文本字段，避免多环境/多节点时无法结构化查阅。
- 不使用纯内存数据库导致服务重启后录入数据丢失。
- 不依赖验收方额外安装 Node.js 或 MySQL 才能跑起项目。

---

## 2. 技术方案对比与选型结论

在方案评审阶段对比了 3 种可行路线：

| 方案 | 架构描述 | 主要权衡 | 结论 |
| :--- | :--- | :--- | :--- |
| **方案一：Spring Boot 一体化单端口 + 内嵌现代前端 + H2 文件库** | Java 17 + Spring Boot 3 提供标准 REST API 与 Swagger；模块化原生 HTML5/CSS3/ES6 单页前端放于 `static/` 目录消费 REST API；默认 H2 文件库持久化并附带 MySQL 切换配置；Maven Wrapper 单命令启动 | **优势**：只需 JDK 17 零外部依赖秒启，无跨域，无外网 CDN 依赖，前后端通过 REST 解耦；**劣势**：前端不采用 Vue/React 工程脚手架 | **已选定**（最契合零依赖开箱验收与内网离线需求） |
| 方案二：前后端分离（Spring Boot + 独立 Vue 3 / React Vite） | 独立 `backend/` 与 `frontend/` 工程，需 Node.js 构建前端 | 工程化规范度高，但本地开发与源码启动强依赖 Node.js，启动链路更重 | 未选 |
| 方案三：Spring Boot + Thymeleaf 服务端模板 | 纯 Java 工程、服务端渲染 HTML | 零 Node 依赖，但动态多行服务器编辑、附件上传回显、视频播放与架构图缩放交互笨重，且不利于提供清晰的 JSON API 演示 | 未选 |

---

## 3. 系统架构与工程规划

### 3.1 技术栈明细（由本设计敲定）
- **运行环境**：Java 17（兼容 OpenJDK / Temurin 17）
- **后端框架**：Spring Boot 3.3.x（Spring Web、Spring Data JPA、Spring Validation）
- **数据库**：
  - 默认 Profile `h2`：H2 嵌入式文件模式（`jdbc:h2:file:./data/ops_platform;MODE=MySQL;DATABASE_TO_LOWER=TRUE;AUTO_SERVER=TRUE`），重启保留数据。
  - 可切换 Profile `mysql`：MySQL 8.x（`application-mysql.yml` + 独立建表脚本 `docs/sql/schema-mysql.sql`），启动时指定 `--spring.profiles.active=mysql` 即可切换。
- **接口文档**：`springdoc-openapi-starter-webmvc-ui`（访问 `/swagger-ui.html`，内网离线依赖打包在 JAR 内，无外网请求），另附 `docs/api-examples.http`。
- **构建与启动（双模式兼容离线与源码）**：
  - 使用 Maven + Maven Wrapper（`./mvnw`）管理源码构建，可执行 `java -jar` 的 Spring Boot Fat JAR 打包输出至 `target/ops-platform-1.0.0.jar`。
  - `start.sh` / `start.bat` 采用**优先离线运行**策略：若检测到已构建的可执行 JAR（`target/ops-platform-*.jar`），直接通过 `java -jar` 启动（纯离线内网、仅需 JDK 17、无需联网下载依赖）；若不存在预构建 JAR，则自动调用 `./mvnw spring-boot:run` 从源码编译启动。
  - Git 源码仓库通过 `.gitignore` 排除 `target/` 构建产物；本机开发完成后执行打包，确保本地交付目录中即包含可直接离线运行的 JAR，同时在《部署与运行说明》中同时覆盖“离线 JAR 一键运行”和“源码构建（含内网/镜像仓库配置）”两种方式。
  - 单端口 `8080` 同时提供前端页面与后端 API（支持通过环境变量 `SERVER_PORT` 覆盖）。
- **文件存储**：本地目录 `./uploads/`（通过 `app.storage.upload-dir` 配置），按 `{bizType}/{yyyyMM}/{uuid}.{ext}` 归档，流式响应支持 HTTP `Range` 请求（视频可拖拽进度条）与 UTF-8 原始文件名下载。

### 3.2 项目目录结构
```text
.
├── pom.xml
├── mvnw / mvnw.cmd / .mvn/
├── start.sh / start.bat
├── README.md
├── docs/
│   ├── 部署与运行说明.md          # 交付物：部署和运行说明文档
│   ├── 数据库设计说明.md          # 交付物：数据库设计说明（含 ER 图与表结构清单）
│   ├── api-examples.http          # 交付物：API 调用测试示例
│   ├── sql/
│   │   └── schema-mysql.sql       # MySQL 8 独立建表 SQL
│   └── superpowers/specs/
│       └── 2026-11-21-ops-management-platform-design.md
└── src/
    ├── main/
    │   ├── java/com/aidept/ops/
    │   │   ├── OpsPlatformApplication.java
    │   │   ├── config/            # WebMvc、OpenAPI、存储属性、首次启动演示数据初始化
    │   │   ├── common/            # 统一返回结构 ApiResponse、业务异常、全局异常处理、枚举
    │   │   ├── controller/        # CategoryController, ManagedSystemController, FileController
    │   │   ├── service/           # CategoryService, ManagedSystemService, FileStorageService
    │   │   ├── repository/        # JPA Repositories
    │   │   ├── entity/            # SystemCategory, ManagedSystem, ServerDeployment, SystemAttachment
    │   │   └── dto/               # Request/Response DTO 与参数校验
    │   └── resources/
    │       ├── application.yml
    │       ├── application-mysql.yml
    │       └── static/            # 内网离线前端（index.html, css/, js/）
    └── test/
        └── java/com/aidept/ops/   # 单元测试与 API 集成测试
```

---

## 4. 数据库设计

采用 4 张规范化核心表，避免循环外键，清晰呈现 `1:N` 实体关系，完整覆盖全部需求字段：

```mermaid
erDiagram
    SYSTEM_CATEGORY ||--o{ MANAGED_SYSTEM : "包含"
    MANAGED_SYSTEM ||--o{ SERVER_DEPLOYMENT : "部署于"
    MANAGED_SYSTEM ||--o{ SYSTEM_ATTACHMENT : "拥有资料"

    SYSTEM_CATEGORY {
        bigint id PK
        varchar name UK "分类名称"
        varchar code UK "分类编码"
        varchar description "分类描述"
        int sort_order "排序"
        datetime created_at
        datetime updated_at
    }

    MANAGED_SYSTEM {
        bigint id PK
        bigint category_id FK "所属分类ID"
        varchar system_code UK "系统编码"
        varchar name "系统名称"
        varchar status "运行状态"
        varchar summary "简介"
        text description "功能描述"
        varchar promo_video_type "视频类型 NONE/LINK/UPLOAD"
        varchar promo_video_url "宣传视频链接"
        varchar dev_owner "开发负责人"
        varchar dev_owner_contact "开发负责人联系方式"
        varchar ops_owner "运维负责人"
        varchar ops_owner_contact "运维负责人联系方式"
        varchar access_url "系统访问地址"
        varchar repo_url "代码仓库地址"
        datetime created_at
        datetime updated_at
    }

    SERVER_DEPLOYMENT {
        bigint id PK
        bigint system_id FK "所属系统ID"
        varchar env_name "环境(生产/测试/开发/预发)"
        varchar server_ip "服务器IP或主机名"
        varchar server_port "服务端口"
        varchar server_spec "服务器配置(CPU/内存/GPU/磁盘/OS)"
        varchar deploy_path "部署路径"
        varchar start_command "启动方式/命令"
        text deploy_notes "补充部署说明"
        int sort_order "排序"
        datetime created_at
        datetime updated_at
    }

    SYSTEM_ATTACHMENT {
        bigint id PK
        bigint system_id FK "所属系统ID(未绑定前为空)"
        varchar biz_type "类型 PROMO_VIDEO/PPT/ARCHITECTURE"
        varchar original_name "原始文件名"
        varchar stored_path "本地相对存储路径"
        varchar content_type "MIME类型"
        bigint file_size "文件大小(字节)"
        datetime created_at
    }
```

### 4.1 关键数据规则
- **服务器与部署合并为按节点/环境组织的子表 `server_deployment`**：同一系统可维护多条环境/节点记录（如测试环境与生产环境，或应用节点与 GPU 推理节点），每条记录同时包含服务器信息（环境、IP、端口、配置）与部署信息（部署路径、启动方式、补充说明），避免服务器和部署命令割裂；保存系统时至少允许 0 条或 N 条，界面默认提供 1 条空行方便录入。
- **附件表 `system_attachment` 统一承载三类上传文件**：
  - `biz_type = PROMO_VIDEO`：当 `managed_system.promo_video_type = 'UPLOAD'` 时，最多关联 1 条宣传视频记录；当切换为 `LINK` 或 `NONE` 时，解绑并清理旧视频文件。
  - `biz_type = PPT`：支持一个系统上传 1 份或多份汇报 PPT（兼容 `.ppt`/`.pptx`/`.pdf`）。
  - `biz_type = ARCHITECTURE`：支持一个系统上传 1 张或多张架构图（兼容 `.png`/`.jpg`/`.jpeg`/`.webp`/`.svg`/`.pdf`）。
- **两步上传与绑定机制**：用户在表单中上传文件时先调用上传接口落盘并写入 `system_attachment`（此时 `system_id = null`）；提交新增/编辑系统时传入关联的 `attachmentIds`，后端在事务内校验并绑定 `system_id`，对编辑中移除的旧附件或删除系统时关联的所有附件同步清理数据库记录与本地磁盘文件（启动或定时也可清理超过 24 小时未绑定的孤儿临时文件）。
- **分类删除保护**：当某个 `system_category` 下仍有关联的 `managed_system` 时，拒绝删除并返回 `409 Conflict` 明确提示，防止产生无归属系统。

---

## 5. REST API 接口规范

所有 JSON 接口统一返回格式：
```json
{ "code": 0, "message": "ok", "data": {} }
```
错误响应使用语义化 HTTP 状态码（`400` 校验失败、`404` 资源不存在、`409` 业务冲突、`413` 文件超限、`500` 服务异常）并返回明确错误消息。

### 5.1 系统分类接口
- `GET /api/v1/categories` — 获取所有分类（按 `sortOrder` 排序，附带各分类下系统数量 `systemCount`）
- `POST /api/v1/categories` — 新增分类
- `PUT /api/v1/categories/{id}` — 修改分类
- `DELETE /api/v1/categories/{id}` — 删除分类（存在关联系统时返回 409）

### 5.2 被管系统接口
- `GET /api/v1/systems` — 查询系统列表，支持查询参数：`categoryId`、`status`、`keyword`（模糊匹配系统名称、编码、功能描述、开发/运维负责人、服务器 IP）
- `GET /api/v1/systems/{id}` — 获取单个系统完整详情（含分类名称、服务器与部署列表、宣传视频、汇报 PPT 列表、架构图列表）
- `POST /api/v1/systems` — 新增被管系统（同时写入服务器部署记录并绑定上传附件）
- `PUT /api/v1/systems/{id}` — 更新被管系统（同步更新服务器部署列表与附件绑定，清理已移除附件）
- `DELETE /api/v1/systems/{id}` — 删除被管系统（级联删除关联表记录及本地磁盘文件）

### 5.3 文件上传与访问接口
- `POST /api/v1/files/upload` — `multipart/form-data`，字段 `file` 与 `bizType`（`PROMO_VIDEO` / `PPT` / `ARCHITECTURE`）。校验白名单扩展名及文件大小（默认上限 200MB，配置项可调），返回附件元信息与 `previewUrl` / `downloadUrl`。
- `GET /api/v1/files/{id}/preview` — 在线预览/流式播放（支持 HTTP `Range` 请求头，支持视频进度条拖动与架构图直接内联展示）。
- `GET /api/v1/files/{id}/download` — 下载原文件（设置 `Content-Disposition: attachment` 并保留 UTF-8 原始文件名）。
- `DELETE /api/v1/files/{id}` — 删除附件记录及磁盘文件（用于表单中取消刚上传的临时附件）。

---

## 6. 前端界面与交互设计

### 6.1 视觉定位与设计令牌
定位为**工程档案与技术运行台账**风格，面向技术人员高频检索与交接查阅，强调高信息密度下的清晰层级与长时间阅读舒适度，不依赖外网资源：
- **色彩**：页面底色 `#F5F7FA`，卡片与面板 `#FFFFFF`，分隔线 `#DCE2EA`，主文字 `#142030`，次级文字 `#526075`，主强调色钴蓝 `#1D5BFF`，代码/命令底色 `#F0F4F8`；状态色：运行中 `#15803D`、维护中 `#B45309`、待下线 `#64748B`、危险操作 `#DC2626`。
- **字体**：系统本地中文无衬线字体栈保证离线清晰渲染；IP、端口、系统编码、部署路径、启动命令统一使用等宽字体并提供一键复制按钮。

### 6.2 页面布局与核心流程
```text
+-----------------------------------------------------------------------------+
| 人工智能事业部 · 运维系统管理平台       [搜索系统名/IP/负责人...] [API文档] [+ 新建系统] |
+-------------------+---------------------------------------------------------+
| 系统分类           | 当前分类标题 + 数量   [状态筛选: 全部 | 运行中 | 维护中]    |
| · 全部系统 (4)     | ------------------------------------------------------- |
| · 大模型与智能体   | 系统台账列表（名称/编码、分类、状态、开发&运维负责人、      |
| · 视觉与算法服务   | 服务器数量、资料完备标签[视频/PPT/架构图]、查看/编辑/删除） |
| · 数据与知识平台   |                                                         |
| · 内部效能工具     | 点击行或“查看详情” -> 进入【系统详情视图】                 |
|                   |  - 基础概览与负责人卡片（含访问地址、代码仓、编辑/删除）    |
| [+ 管理分类]       |  - 功能描述                                             |
|                   |  - 服务器与部署信息表（按环境展示，IP/路径/启动命令一键复制）|
|                   |  - 架构图画廊（点击全屏放大预览 + 下载）                   |
|                   |  - 宣传视频（上传文件内置播放器播放 / 外链卡片跳转）        |
|                   |  - 汇报 PPT 列表（文件名、大小、上传时间、下载）            |
+-------------------+---------------------------------------------------------+
```

- **新增 / 编辑系统抽屉（宽屏侧滑抽屉）**：分 4 个区块（基础信息与负责人、服务器与部署清单动态增删行、宣传视频来源切换与上传、架构图与 PPT 上传清单），带表单前端校验与后端错误提示，支持上传进度反馈与即时预览/移除。
- **分类管理弹窗**：支持新增、重命名、调整排序及删除空分类，变更后左侧导航栏即时刷新。
- **响应式**：桌面端默认左右分栏；窄屏下侧边栏可折叠，表格支持横向滚动，确保在不同分辨率笔记本上均无错位。

---

## 7. 预置演示数据与安全边界

### 7.1 首次启动预置数据
仅在数据库为空（`system_category` 记录数为 0）时由启动初始化器自动灌入（可通过配置 `app.seed.enabled=false` 关闭）：
- 4 个分类：大模型与智能体、视觉与算法服务、数据与知识平台、内部效能工具。
- 4 个示例被管系统（如“企业级知识库问答平台”“工业视觉质检推理平台”“AI 数据标注与治理平台”“模型服务网关与评测中心”），涵盖不同分类与状态、多环境服务器与部署命令，并自动生成配套的本地示例架构图（SVG）与示例汇报文件（PPTX/PDF）及视频链接/示例视频，让验收者打开首页就能完整验证所有字段与交互。

### 7.2 基础安全与健壮性
- 虽不做复杂用户权限，但仍严格防护：上传文件名做路径穿越清理（禁止 `../`），仅允许白名单扩展名，使用 UUID 重命名落盘文件；所有用户文本输出到前端均进行 HTML 转义防 XSS；JPA 参数化查询防 SQL 注入；全局异常处理避免向前端泄露原始堆栈。

---

## 8. 交付物与自检对齐

| 任务书要求交付物 | 对应路径 / 入口 |
| :--- | :--- |
| 后端服务源代码（Java 17 + Spring Boot） | `src/main/java/com/aidept/ops/**`、`pom.xml`、`./mvnw`、`start.sh` |
| 前端访问界面与 API 测试示例 | Web 首页 `http://localhost:8080`、Swagger UI `http://localhost:8080/swagger-ui.html`、`docs/api-examples.http` |
| 系统部署和运行说明文档 | `docs/部署与运行说明.md` |
| 数据库设计说明（含 ER 图与表结构清单） | `docs/数据库设计说明.md` + `docs/sql/schema-mysql.sql` |

---

## 9. 留给实现阶段决定的细节
- 具体 Spring Boot 3.3.x 与 springdoc 小版本号（以本机可解析的稳定版本为准）。
- 前端具体 JS 模块文件拆分方式与弹窗动画细节。
- 测试用例的细粒度覆盖清单（需保证核心 Service、Controller CRUD、文件上传下载与分类删除保护均有自动化测试通过）。
