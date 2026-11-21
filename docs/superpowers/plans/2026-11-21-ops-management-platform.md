# 部门运维系统管理平台（T-13）实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 基于 Java 17 + Spring Boot 3 构建零外部依赖、单端口一键启动的部门运维系统管理平台，完整支持被管系统 9 类核心字段的增删改查、分类浏览、本地附件上传预览下载、MySQL 8 切换配置及全部交付文档。

**Architecture:** 采用 Spring Boot 3 单体一体化架构：后端通过 Spring Data JPA 映射 4 张无循环外键的规范化表（`system_category`、`managed_system`、`server_deployment`、`system_attachment`），默认使用 H2 文件模式持久化并附带 MySQL 8 Profile 与独立 DDL；前端以模块化原生 HTML5/CSS3/ES6 置于 `src/main/resources/static/`，零外网 CDN 依赖，直接消费 `/api/v1/*` REST API；`start.sh`/`start.bat` 优先直接 `java -jar` 启动预构建 Fat JAR，缺失时回退至 `./mvnw spring-boot:run`。

**Tech Stack:** Java 17 (Temurin 17), Spring Boot 3.3.5 (Web, Data JPA, Validation), H2 Database (File/MySQL mode), MySQL Connector/J, springdoc-openapi 2.6.0, Maven Wrapper (`./mvnw`), Vanilla HTML5/CSS3/ES6 Modules, JUnit 5 + MockMvc.

**Spec:** [2026-11-21-ops-management-platform-design.md](file:///Users/liujinlin/Documents/gemini%20yunweixit/docs/superpowers/specs/2026-11-21-ops-management-platform-design.md)

## Global Constraints

- 运行环境硬性要求 Java 17 + Spring Boot，本机执行 Maven/Java 命令时如未设置 `JAVA_HOME`，统一显式使用 `JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-17.jdk/Contents/Home`。
- 不实现登录认证或复杂 RBAC 权限控制；默认内网访问者具备完整读写权限。
- 严禁依赖任何外网 CDN（字体、CSS、JS、图标库全部使用本地/系统资源或内联 SVG）。
- 所有 JSON REST 接口统一返回 `ApiResponse<T>`：`{"code": 0, "message": "ok", "data": ...}`，错误使用语义化 HTTP 状态码（`400`/`404`/`409`/`413`/`500`）。
- 所有 9 类需求字段必须可录入、编辑、展示与删除：系统名称、功能描述、宣传视频（上传或链接）、汇报 PPT（上传）、架构图（上传）、服务器信息（IP/环境/配置）、部署信息（部署路径/启动方式）、开发负责人、运维负责人，并支持按系统分类浏览。
- 文件上传默认上限 `200MB`（可配置），存放在 `./uploads/{bizType}/{yyyyMM}/{uuid}.{ext}`，并严格校验白名单扩展名和文件名消毒。
- 交付文档必须完整包含：`docs/部署与运行说明.md`、`docs/数据库设计说明.md`（含 Mermaid ER 图与 4 张表的完整表结构清单）、`docs/sql/schema-mysql.sql`、`docs/api-examples.http`、`README.md`。

## Review Focus

1. **多服务器系统按关键词/IP 检索去重**：一个被管系统关联多条 `server_deployment` 时，按系统名或子表 IP 模糊查询不得返回重复系统记录，且能命中任意子表 IP（归属 Task 4 `ManagedSystemControllerTest`）。
2. **视频模式切换与系统更新/删除后的磁盘文件清理**：`promoVideoType` 从 `UPLOAD` 切为 `LINK`/`NONE`，或更新移除 PPT/架构图、删除整个系统时，必须同步删除本地磁盘上的对应文件，不得遗留僵尸文件（归属 Task 4 `ManagedSystemControllerTest`）。
3. **恶意/异常文件与不安全外链防护**：上传路径穿越文件名（如 `../../evil.png`）、非白名单后缀（`.sh`/`.exe`）、空文件，中文原始文件名下载编码，以及宣传视频传入 `javascript:` 非法协议 URL，必须安全拒绝或正确编码（归属 Task 3 `FileControllerTest` 与 Task 4 `ManagedSystemControllerTest`）。
4. **跨系统或错类型附件绑定防护**：创建/更新系统时若传入已绑定到其他系统的附件 ID，或把 `PPT` 附件 ID 传入 `architectureFileIds`/`promoVideoFileId`，必须拒绝并返回 `409`/`400`（归属 Task 4 `ManagedSystemControllerTest`）。
5. **视频 HTTP Range 分片播放与非空分类删除保护**：预览视频携带 `Range: bytes=0-15` 必须返回 `206 Partial Content` 以保证浏览器拖动进度条；删除仍有关联系统的分类必须返回 `409 Conflict`（归属 Task 3 `FileControllerTest` 与 Task 2 `CategoryControllerTest`）。

---

## File Map

| 模块 | 文件路径 | 职责 |
| :--- | :--- | :--- |
| 构建与配置 | `pom.xml`, `mvnw`, `mvnw.cmd`, `.mvn/**`, `.gitignore`, `src/main/resources/application.yml`, `application-mysql.yml`, `src/test/resources/application-test.yml` | Maven 工程、Wrapper、H2/MySQL/Test Profile 配置 |
| 通用与配置 | `src/main/java/com/aidept/ops/OpsPlatformApplication.java`, `common/{ApiResponse,BusinessException,GlobalExceptionHandler,SystemStatus,PromoVideoType,AttachmentBizType}.java`, `config/{StorageProperties,OpenApiConfig,SeedDataInitializer}.java` | 启动入口、统一响应、全局异常、枚举、配置属性与演示数据初始化 |
| 实体与仓储 | `entity/{SystemCategory,ManagedSystem,ServerDeployment,SystemAttachment}.java`, `repository/{SystemCategory,ManagedSystem,ServerDeployment,SystemAttachment}Repository.java` | 4 张核心表 JPA 映射与数据访问 |
| 分类模块 | `dto/{CategoryRequest,CategoryResponse}.java`, `service/CategoryService.java`, `controller/CategoryController.java` | 系统分类 CRUD 与删除保护 |
| 文件模块 | `dto/AttachmentResponse.java`, `service/FileStorageService.java`, `controller/FileController.java` | 本地上传校验、Range 流式预览、中文名下载与磁盘清理 |
| 系统台账模块 | `dto/{ServerDeploymentDto,ManagedSystemRequest,ManagedSystemSummaryResponse,ManagedSystemDetailResponse}.java`, `service/ManagedSystemService.java`, `controller/ManagedSystemController.java` | 被管系统全字段 CRUD、组合检索、多服务器同步与附件绑定 |
| 前端离线 SPA | `src/main/resources/static/{index.html,css/app.css,js/api.js,js/utils.js,js/app.js}` | 工程台账风格 Web 界面（分类导航、检索、详情、抽屉编辑、画廊缩放、视频播放） |
| 脚本与文档 | `start.sh`, `start.bat`, `docs/sql/schema-mysql.sql`, `docs/数据库设计说明.md`, `docs/部署与运行说明.md`, `docs/api-examples.http`, `README.md` | 双模式启动脚本、MySQL DDL 与全部交付文档 |

---

### Task 1: Project Bootstrap, Core Entities, Repositories & API Foundation

**Files:**
- Create: `.gitignore`, `pom.xml`, `mvnw`, `mvnw.cmd`, `.mvn/wrapper/maven-wrapper.properties`
- Create: `src/main/resources/application.yml`, `src/main/resources/application-mysql.yml`, `src/test/resources/application-test.yml`
- Create: `src/main/java/com/aidept/ops/OpsPlatformApplication.java`
- Create: `src/main/java/com/aidept/ops/common/ApiResponse.java`
- Create: `src/main/java/com/aidept/ops/common/BusinessException.java`
- Create: `src/main/java/com/aidept/ops/common/GlobalExceptionHandler.java`
- Create: `src/main/java/com/aidept/ops/common/SystemStatus.java`
- Create: `src/main/java/com/aidept/ops/common/PromoVideoType.java`
- Create: `src/main/java/com/aidept/ops/common/AttachmentBizType.java`
- Create: `src/main/java/com/aidept/ops/config/StorageProperties.java`
- Create: `src/main/java/com/aidept/ops/config/OpenApiConfig.java`
- Create: `src/main/java/com/aidept/ops/entity/SystemCategory.java`
- Create: `src/main/java/com/aidept/ops/entity/ManagedSystem.java`
- Create: `src/main/java/com/aidept/ops/entity/ServerDeployment.java`
- Create: `src/main/java/com/aidept/ops/entity/SystemAttachment.java`
- Create: `src/main/java/com/aidept/ops/repository/SystemCategoryRepository.java`
- Create: `src/main/java/com/aidept/ops/repository/ManagedSystemRepository.java`
- Create: `src/main/java/com/aidept/ops/repository/ServerDeploymentRepository.java`
- Create: `src/main/java/com/aidept/ops/repository/SystemAttachmentRepository.java`
- Test: `src/test/java/com/aidept/ops/repository/RepositoryMappingTest.java`

**Interfaces:**
- Produces:
  - `ApiResponse<T>`: static `ok(T data)`, `ok()`, `error(int code, String message)`
  - `BusinessException(HttpStatus status, String message)` with `getStatus()`
  - Enums: `SystemStatus { RUNNING, MAINTENANCE, DEPRECATED }`, `PromoVideoType { NONE, LINK, UPLOAD }`, `AttachmentBizType { PROMO_VIDEO, PPT, ARCHITECTURE }`
  - `StorageProperties`: `@ConfigurationProperties(prefix = "app.storage")` with `String uploadDir` (default `./uploads`) and `long maxFileSizeBytes` (default `209715200L`)
  - Entities matching Section 4 of the spec verbatim (`SystemCategory`, `ManagedSystem`, `ServerDeployment`, `SystemAttachment`) with `@PrePersist`/`@PreUpdate` timestamps
  - Repositories:
    - `SystemCategoryRepository`: `findAllByOrderBySortOrderAscIdAsc()`, `existsByName(String)`, `existsByCode(String)`, `existsByNameAndIdNot(String, Long)`, `existsByCodeAndIdNot(String, Long)`
    - `ManagedSystemRepository`: `countByCategoryId(Long)`, `existsBySystemCode(String)`, `existsBySystemCodeAndIdNot(String, Long)`, `searchSystems(Long categoryId, SystemStatus status, String keyword)` (JPQL `SELECT DISTINCT s FROM ManagedSystem s LEFT JOIN s.deployments d ...` matching name, systemCode, summary, description, devOwner, opsOwner, `d.serverIp`)
    - `ServerDeploymentRepository`: `findBySystemIdOrderBySortOrderAscIdAsc(Long)`
    - `SystemAttachmentRepository`: `findBySystemIdOrderByCreatedAtAscIdAsc(Long)`, `findBySystemIdAndBizTypeOrderByCreatedAtAscIdAsc(Long, AttachmentBizType)`, `findBySystemIdIsNullAndCreatedAtBefore(LocalDateTime)`

- [ ] **Step 1: Initialize Git repository, `.gitignore`, Maven project (`pom.xml`) and Maven Wrapper (`./mvnw`)**
  - Configure `pom.xml` with `spring-boot-starter-parent:3.3.5`, `java.version=17`, artifact `ops-platform` version `1.0.0`, dependencies: `spring-boot-starter-web`, `spring-boot-starter-data-jpa`, `spring-boot-starter-validation`, `com.h2database:h2`, `com.mysql:mysql-connector-j`, `org.springdoc:springdoc-openapi-starter-webmvc-ui:2.6.0`, `spring-boot-starter-test`.
  - Add `.gitignore` excluding `target/`, `data/`, `uploads/`, `.idea/`, `*.iml`, `.DS_Store`.
  - Bootstrap Maven Wrapper (`mvnw`, `mvnw.cmd`, `.mvn/wrapper/maven-wrapper.properties` using Apache Maven 3.9.9 wrapper script) so only JDK 17 is needed.

- [ ] **Step 2: Create configuration profiles (`application.yml`, `application-mysql.yml`, `application-test.yml`)**
  - `application.yml`: port `${SERVER_PORT:8080}`, H2 file URL `jdbc:h2:file:./data/ops_platform;MODE=MySQL;DATABASE_TO_LOWER=TRUE;AUTO_SERVER=TRUE`, `ddl-auto: update`, multipart max-file-size/max-request-size `200MB`, `app.storage.upload-dir: ${OPS_UPLOAD_DIR:./uploads}`, `app.seed.enabled: ${OPS_SEED_ENABLED:true}`, H2 console disabled by default (`spring.h2.console.enabled: false`), springdoc path `/swagger-ui.html`.
  - `application-mysql.yml`: MySQL 8 JDBC URL (`${DB_URL:jdbc:mysql://localhost:3306/ops_platform?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai}`), username/password env vars, `ddl-auto: validate`.
  - `application-test.yml`: H2 in-memory URL `jdbc:h2:mem:ops_test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1`, `ddl-auto: create-drop`, `app.seed.enabled: false`, temp upload dir `${java.io.tmpdir}/ops-platform-test-uploads`.

- [ ] **Step 3: Write failing `RepositoryMappingTest`**
  ```java
  @DataJpaTest
  @ActiveProfiles("test")
  class RepositoryMappingTest {
      // testPersistFullGraphAndDistinctSearchByServerIp:
      // saves 1 category, 1 system with 2 deployments (10.10.1.11, 10.10.1.12) and 2 attachments;
      // asserts searchSystems(null, null, "10.10.1.12") returns size 1;
      // asserts searchSystems(category.getId(), SystemStatus.RUNNING, "知识库") returns size 1;
      // asserts countByCategoryId returns 1;
      // deletes system and asserts deployments & attachments cascade-delete cleanly.
  }
  ```

- [ ] **Step 4: Run test to verify it fails before entity/repository classes exist**
  - Run: `JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-17.jdk/Contents/Home ./mvnw test -Dtest=RepositoryMappingTest`
  - Expected: Compilation failure (missing entity/repository classes).

- [ ] **Step 5: Implement `OpsPlatformApplication`, `common/*`, `config/{StorageProperties,OpenApiConfig}`, `entity/*`, and `repository/*`**
  - `GlobalExceptionHandler` handles `BusinessException`, `MethodArgumentNotValidException` (aggregates field errors into 400), `MaxUploadSizeExceededException` (413), `HttpMessageNotReadableException` (400), and unexpected `Exception` (500 without leaking stack traces).
  - `ManagedSystem` owns `@OneToMany(mappedBy = "system", cascade = CascadeType.ALL, orphanRemoval = true)` for `deployments` and `@OneToMany(mappedBy = "system", cascade = CascadeType.REMOVE)` for `attachments` (avoiding circular FK).

- [ ] **Step 6: Run `RepositoryMappingTest` to verify it passes**
  - Run: `JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-17.jdk/Contents/Home ./mvnw test -Dtest=RepositoryMappingTest`
  - Expected: `Tests run: 1, Failures: 0, Errors: 0` (BUILD SUCCESS).

- [ ] **Step 7: Commit Task 1**
  - `git add` all created files and commit: `feat: bootstrap Spring Boot 3 project, core entities, repositories and API foundation`

---

### Task 2: Category Management Module (`CategoryService` & `CategoryController`)

**Files:**
- Create: `src/main/java/com/aidept/ops/dto/CategoryRequest.java`
- Create: `src/main/java/com/aidept/ops/dto/CategoryResponse.java`
- Create: `src/main/java/com/aidept/ops/service/CategoryService.java`
- Create: `src/main/java/com/aidept/ops/controller/CategoryController.java`
- Test: `src/test/java/com/aidept/ops/controller/CategoryControllerTest.java`

**Interfaces:**
- Consumes: `SystemCategory`, `SystemCategoryRepository`, `ManagedSystemRepository`, `ApiResponse`, `BusinessException`
- Produces:
  - `CategoryRequest(String name, String code, String description, Integer sortOrder)` (`@NotBlank name`, max lengths matching DB)
  - `CategoryResponse(Long id, String name, String code, String description, Integer sortOrder, long systemCount, LocalDateTime createdAt, LocalDateTime updatedAt)`
  - `CategoryService`: `listCategories()`, `getEntity(Long id)`, `createCategory(CategoryRequest)`, `updateCategory(Long id, CategoryRequest)`, `deleteCategory(Long id)`
  - REST endpoints under `/api/v1/categories`: `GET`, `POST` (201), `PUT /{id}`, `DELETE /{id}`

- [ ] **Step 1: Write failing `CategoryControllerTest`**
  ```java
  @SpringBootTest
  @AutoConfigureMockMvc
  @ActiveProfiles("test")
  class CategoryControllerTest {
      // testCreateListUpdateDeleteCategory: creates two categories with sortOrder 20 and 10,
      // asserts GET returns sorted order [10, 20] with systemCount=0, updates name, deletes empty category -> 200.
      // testDuplicateNameOrCodeReturns409: creating second category with same name or code returns HTTP 409.
      // testBlankNameReturns400: POST with blank name returns HTTP 400 with field error.
      // testDeleteNonEmptyCategoryReturns409: links a ManagedSystem to category, asserts DELETE returns HTTP 409 and category still exists.
  }
  ```

- [ ] **Step 2: Run test to verify failure**
  - Run: `JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-17.jdk/Contents/Home ./mvnw test -Dtest=CategoryControllerTest`
  - Expected: FAIL (controller/DTO classes not found or 404).

- [ ] **Step 3: Implement `CategoryRequest`, `CategoryResponse`, `CategoryService`, and `CategoryController`**
  - If `code` is blank on create, auto-generate a URL-safe uppercase slug (e.g. `CAT-` + 8-char uppercase UUID prefix) so UI users don't have to invent codes manually.
  - Validate unique `name` and `code` on create/update -> `BusinessException(HttpStatus.CONFLICT, ...)`.
  - Check `managedSystemRepository.countByCategoryId(id) > 0` before delete -> `BusinessException(HttpStatus.CONFLICT, "该分类下仍有关联系统，请先迁移或删除关联系统")`.

- [ ] **Step 4: Run `CategoryControllerTest` to verify pass**
  - Run: `JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-17.jdk/Contents/Home ./mvnw test -Dtest=CategoryControllerTest`
  - Expected: All 4 tests PASS.

- [ ] **Step 5: Commit Task 2**
  - `git add` Task 2 files and commit: `feat: implement system category CRUD API with non-empty delete protection`

---

### Task 3: Local File Upload, HTTP Range Streaming Preview & Download (`FileStorageService` & `FileController`)

**Files:**
- Create: `src/main/java/com/aidept/ops/dto/AttachmentResponse.java`
- Create: `src/main/java/com/aidept/ops/service/FileStorageService.java`
- Create: `src/main/java/com/aidept/ops/controller/FileController.java`
- Test: `src/test/java/com/aidept/ops/controller/FileControllerTest.java`

**Interfaces:**
- Consumes: `SystemAttachment`, `SystemAttachmentRepository`, `AttachmentBizType`, `StorageProperties`, `ApiResponse`, `BusinessException`
- Produces:
  - `AttachmentResponse(Long id, Long systemId, AttachmentBizType bizType, String originalName, String contentType, Long fileSize, String previewUrl, String downloadUrl, LocalDateTime createdAt)`
  - `FileStorageService`:
    - `upload(MultipartFile file, AttachmentBizType bizType) -> AttachmentResponse`
    - `storeBytes(byte[] bytes, String originalName, String contentType, AttachmentBizType bizType, ManagedSystem system) -> SystemAttachment` (used by `SeedDataInitializer` too)
    - `getAttachment(Long id) -> SystemAttachment`
    - `resolveFilePath(SystemAttachment attachment) -> Path` (with normalized path traversal guard inside `uploadDir`)
    - `deleteAttachment(Long id)` and `deleteAttachments(Collection<SystemAttachment>)` (deletes DB row + safely deletes disk file via `Files.deleteIfExists`)
    - `toResponse(SystemAttachment) -> AttachmentResponse`
    - `cleanupOrphanFiles(Duration maxAge)`
  - REST endpoints under `/api/v1/files`:
    - `POST /upload` (`file`, `bizType`) -> 201 `ApiResponse<AttachmentResponse>`
    - `GET /{id}/preview` -> supports optional `Range` header (`206 Partial Content` with `ResourceRegion`, `Accept-Ranges: bytes`) or full `200 OK`
    - `GET /{id}/download` -> `200 OK` with `Content-Disposition: attachment; filename*=UTF-8''...`
    - `DELETE /{id}` -> `200 OK`

- [ ] **Step 1: Write failing `FileControllerTest`**
  ```java
  @SpringBootTest
  @AutoConfigureMockMvc
  @ActiveProfiles("test")
  class FileControllerTest {
      // testUploadPreviewRangeAndDownloadChineseFilename:
      // uploads a 64-byte dummy .mp4 as PROMO_VIDEO named "部门宣传片 2026.mp4",
      // asserts HTTP 201 and disk file exists;
      // requests GET /api/v1/files/{id}/preview with header "Range: bytes=0-15" -> asserts HTTP 206, Content-Length=16, Content-Range starts with "bytes 0-15/64";
      // requests GET /api/v1/files/{id}/download -> asserts HTTP 200 and Content-Disposition contains UTF-8 encoded Chinese filename;
      // requests DELETE /api/v1/files/{id} -> asserts HTTP 200 and disk file no longer exists.
      // testRejectDisallowedExtensionAndEmptyFile:
      // uploading ".sh" as PPT returns 400; uploading empty 0-byte ".png" as ARCHITECTURE returns 400.
      // testSanitizePathTraversalFilename:
      // uploading "../../etc/架构图.png" as ARCHITECTURE stores under uploadDir/architecture/... with sanitized originalName "架构图.png" and never escapes uploadDir.
  }
  ```

- [ ] **Step 2: Run test to verify failure**
  - Run: `JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-17.jdk/Contents/Home ./mvnw test -Dtest=FileControllerTest`
  - Expected: FAIL (missing classes).

- [ ] **Step 3: Implement `AttachmentResponse`, `FileStorageService`, and `FileController`**
  - Extension allow-lists:
    - `PROMO_VIDEO`: `mp4`, `webm`, `mov`, `m4v`
    - `PPT`: `ppt`, `pptx`, `pdf`
    - `ARCHITECTURE`: `png`, `jpg`, `jpeg`, `webp`, `svg`, `pdf`
  - Sanitize `originalFilename` by stripping directory separators (`/` and `\`) and control characters; generate physical filename `UUID.randomUUID() + "." + ext` under `{uploadDir}/{bizType.name().toLowerCase()}/{yyyyMM}/`.
  - In `preview`, parse `HttpHeaders.getRange()`; if range present, return `ResponseEntity<ResourceRegion>` with status `206` (chunk size up to 2MB) and `Accept-Ranges: bytes`; for `image/svg+xml` set `Content-Security-Policy: sandbox` header to prevent inline script execution.

- [ ] **Step 4: Run `FileControllerTest` to verify pass**
  - Run: `JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-17.jdk/Contents/Home ./mvnw test -Dtest=FileControllerTest`
  - Expected: All 3 tests PASS.

- [ ] **Step 5: Commit Task 3**
  - `git add` Task 3 files and commit: `feat: implement local file upload, Range preview streaming and safe download`

---

### Task 4: Managed System CRUD, Multi-Server Deployment & Attachment Binding (`ManagedSystemService` & `ManagedSystemController`)

**Files:**
- Create: `src/main/java/com/aidept/ops/dto/ServerDeploymentDto.java`
- Create: `src/main/java/com/aidept/ops/dto/ManagedSystemRequest.java`
- Create: `src/main/java/com/aidept/ops/dto/ManagedSystemSummaryResponse.java`
- Create: `src/main/java/com/aidept/ops/dto/ManagedSystemDetailResponse.java`
- Create: `src/main/java/com/aidept/ops/service/ManagedSystemService.java`
- Create: `src/main/java/com/aidept/ops/controller/ManagedSystemController.java`
- Test: `src/test/java/com/aidept/ops/controller/ManagedSystemControllerTest.java`

**Interfaces:**
- Consumes: `CategoryService`, `FileStorageService`, `ManagedSystemRepository`, `SystemAttachmentRepository`, `AttachmentResponse`, `SystemStatus`, `PromoVideoType`, `AttachmentBizType`
- Produces:
  - `ServerDeploymentDto(Long id, @NotBlank String envName, @NotBlank String serverIp, String serverPort, @NotBlank String serverSpec, @NotBlank String deployPath, @NotBlank String startCommand, String deployNotes, Integer sortOrder)`
  - `ManagedSystemRequest`: `@NotNull categoryId`, `systemCode` (optional), `@NotBlank name`, `status` (default `RUNNING`), `summary`, `@NotBlank description`, `promoVideoType` (default `NONE`), `promoVideoUrl`, `promoVideoFileId`, `List<Long> pptFileIds`, `List<Long> architectureFileIds`, `@NotBlank devOwner`, `devOwnerContact`, `@NotBlank opsOwner`, `opsOwnerContact`, `accessUrl`, `repoUrl`, `@Valid List<ServerDeploymentDto> deployments`
  - `ManagedSystemSummaryResponse`: `id, categoryId, categoryName, systemCode, name, status, summary, devOwner, opsOwner, serverCount, primaryIp, hasVideo, pptCount, architectureCount, updatedAt`
  - `ManagedSystemDetailResponse`: all system fields + `categoryName`, `List<ServerDeploymentDto> deployments`, `AttachmentResponse promoVideoFile`, `List<AttachmentResponse> pptFiles`, `List<AttachmentResponse> architectureFiles`, `createdAt`, `updatedAt`
  - REST endpoints under `/api/v1/systems`: `GET` (`categoryId`, `status`, `keyword`), `GET /{id}`, `POST` (201), `PUT /{id}`, `DELETE /{id}`

- [ ] **Step 1: Write failing `ManagedSystemControllerTest`**
  ```java
  @SpringBootTest
  @AutoConfigureMockMvc
  @ActiveProfiles("test")
  class ManagedSystemControllerTest {
      // testFullCrudLifecycleWithAttachmentsAndDeployments:
      // creates category, uploads 1 video + 1 PPT + 1 architecture diagram,
      // POST /api/v1/systems with 2 server deployments (生产 10.20.1.10, 测试 10.20.2.20) and all 3 uploaded attachment IDs -> 201;
      // GET /api/v1/systems?keyword=10.20.2.20 -> asserts exactly 1 result (no duplicate rows) and serverCount=2, hasVideo=true, pptCount=1, architectureCount=1;
      // GET /api/v1/systems/{id} -> asserts all 9 required field groups present;
      // PUT /api/v1/systems/{id} switching promoVideoType from UPLOAD to LINK ("https://intranet.local/demo.mp4") and removing PPT -> asserts old video & PPT disk files are deleted;
      // DELETE /api/v1/systems/{id} -> asserts 200, GET returns 404, and remaining architecture diagram disk file is deleted.
      // testRejectUnsafePromoVideoUrlReturns400:
      // POST with promoVideoType=LINK and promoVideoUrl="javascript:alert(1)" -> returns 400.
      // testRejectMismatchedBizTypeOrCrossSystemAttachment:
      // passing a PPT attachment ID into architectureFileIds -> returns 400;
      // passing an attachment already owned by system A into system B -> returns 409.
  }
  ```

- [ ] **Step 2: Run test to verify failure**
  - Run: `JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-17.jdk/Contents/Home ./mvnw test -Dtest=ManagedSystemControllerTest`
  - Expected: FAIL (missing classes).

- [ ] **Step 3: Implement DTOs, `ManagedSystemService`, and `ManagedSystemController`**
  - Validate `promoVideoType`:
    - `LINK`: `promoVideoUrl` must be non-blank and start with `http://` or `https://` (case-insensitive); ignore/clear any `promoVideoFileId`.
    - `UPLOAD`: `promoVideoFileId` must be non-null and reference a `PROMO_VIDEO` attachment; clear `promoVideoUrl`.
    - `NONE`: clear `promoVideoUrl` and detach any video attachment.
  - Also validate optional `accessUrl` / `repoUrl` (if non-blank, must start with `http://` or `https://`).
  - Attachment binding helper `syncAttachments(ManagedSystem system, Long videoId, List<Long> pptIds, List<Long> archIds)`:
    - Verify every referenced attachment exists (404), has matching `bizType` (400), and has `attachment.system == null || attachment.system.id.equals(system.id)` (409).
    - Bind desired attachments to `system`; compute previously bound attachments not in the new desired set and call `fileStorageService.deleteAttachments(removed)`.
  - On `deleteSystem(id)`: fetch all attachments for `id`, delete `ManagedSystem` (cascading deployments & attachments), and delete disk files via `fileStorageService.deleteAttachments(...)`.

- [ ] **Step 4: Run `ManagedSystemControllerTest` to verify pass**
  - Run: `JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-17.jdk/Contents/Home ./mvnw test -Dtest=ManagedSystemControllerTest`
  - Expected: All 3 tests PASS.

- [ ] **Step 5: Commit Task 4**
  - `git add` Task 4 files and commit: `feat: implement managed system CRUD, multi-server sync, search and safe attachment binding`

---

### Task 5: Seed Data Initializer & Offline Web UI (`static/`)

**Files:**
- Create: `src/main/java/com/aidept/ops/config/SeedDataInitializer.java`
- Create: `src/main/resources/static/index.html`
- Create: `src/main/resources/static/css/app.css`
- Create: `src/main/resources/static/js/api.js`
- Create: `src/main/resources/static/js/utils.js`
- Create: `src/main/resources/static/js/app.js`
- Test: `src/test/java/com/aidept/ops/config/SeedDataInitializerTest.java`

**Interfaces:**
- Consumes: `SystemCategoryRepository`, `ManagedSystemRepository`, `FileStorageService`, all `/api/v1/*` REST endpoints
- Produces:
  - `SeedDataInitializer implements ApplicationRunner`: guarded by `@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)` and `if (categoryRepository.count() > 0) return;`, creates 4 categories ("大模型与智能体", "视觉与算法服务", "数据与知识平台", "内部效能工具") and 4 realistic AI-department systems with multi-env deployments, real generated SVG architecture diagrams, minimal valid `.pdf`/`.pptx` presentation files, and both `LINK` and `UPLOAD` promo video examples.
  - Web UI served at `http://localhost:8080/` covering:
    1. Top bar: platform title (`人工智能事业部 · 运维系统管理平台`), global search input (matches name/code/IP/owner), Swagger API link (`/swagger-ui.html`), `+ 新建系统` CTA.
    2. Left sidebar (`240px`): `全部系统` + dynamic category list with system counts + `管理分类` button.
    3. Main list view: current category header, status filter pills (`全部` / `运行中` / `维护中` / `待下线`), structured ledger table showing system name & code, category badge, status pill, dev & ops owners, server count & primary IP, material completeness badges (`视频` / `PPT` / `架构图`), and `详情` / `编辑` / `删除` actions.
    4. Detail workspace view (replaces main pane with `返回列表` breadcrumb): header with metadata & actions, 功能描述 + access/repo links, 服务器与部署信息表 (grouped cards/rows with one-click copy buttons for IP, deploy path, start command), 架构图画廊 (click to open full-screen zoomable lightbox + download), 宣传视频 section (native `<video controls>` player for `UPLOAD` or link launch card for `LINK`), 汇报 PPT 列表 (size, timestamp, download button).
    5. Create/Edit slide-over drawer: 4 clear sections covering every required field, dynamic `+ 添加服务器/部署` rows, radio switcher for promo video (`暂无` / `链接` / `上传视频`) with upload progress bar, drag/click upload zones for Architecture diagrams & PPTs with instant remove/preview, clear validation errors.
    6. Category management modal: add, edit, sort order, delete (surfaces backend 409 message cleanly).

- [ ] **Step 1: Write failing `SeedDataInitializerTest`**
  ```java
  @SpringBootTest
  @ActiveProfiles("test")
  class SeedDataInitializerTest {
      // Injects SeedDataInitializer directly (or invokes seedIfEmpty() method) on empty DB;
      // asserts 4 categories and 4 managed systems created, every system has >= 1 deployment,
      // at least 1 architecture diagram file and 1 PPT file exist physically on disk;
      // invokes seedIfEmpty() a second time and asserts counts remain exactly 4 and 4 (idempotent).
  }
  ```

- [ ] **Step 2: Run test to verify failure**
  - Run: `JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-17.jdk/Contents/Home ./mvnw test -Dtest=SeedDataInitializerTest`
  - Expected: FAIL (`SeedDataInitializer` not found).

- [ ] **Step 3: Implement `SeedDataInitializer`**
  - Extract `public void seedIfEmpty()` called from `run(ApplicationArguments)` so tests can invoke it deterministically even with `app.seed.enabled=false`.
  - Generate crisp, legible Chinese SVG architecture diagrams (clean layered boxes & arrows) and valid minimal `.pdf` / `.pptx` (ZIP with valid OpenXML Presentation parts) sample files on disk via `fileStorageService.storeBytes(...)`, plus a small valid sample `.mp4` or webm bytes / video link so every download/preview works out of the box.

- [ ] **Step 4: Run `SeedDataInitializerTest` to verify pass**
  - Run: `JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-17.jdk/Contents/Home ./mvnw test -Dtest=SeedDataInitializerTest`
  - Expected: PASS.

- [ ] **Step 5: Implement offline Web UI (`index.html`, `css/app.css`, `js/api.js`, `js/utils.js`, `js/app.js`)**
  - Strictly apply the design tokens from Spec Section 6.1 (`#F5F7FA`, `#FFFFFF`, `#DCE2EA`, `#142030`, `#526075`, `#1D5BFF`, `#F0F4F8`, status palette), zero external CDN references, HTML-escaped dynamic rendering, keyboard-accessible focus rings and `Escape` to close modals/lightbox/drawer, responsive mobile/tablet fallback.

- [ ] **Step 6: Verify UI + API live integration**
  - Start the app with `./mvnw spring-boot:run`, verify HTTP 200 on `/`, `/css/app.css`, `/js/app.js`, `/swagger-ui/index.html`, `/api/v1/categories`, `/api/v1/systems`, and inspect rendered pages & interactions (category switch, detail view, architecture lightbox, create/edit/delete flow) via browser/verification checks, then stop the server.

- [ ] **Step 7: Commit Task 5**
  - `git add` Task 5 files and commit: `feat: add first-boot AI-dept seed data and offline operations ledger Web UI`

---

### Task 6: Dual-Mode Startup Scripts, MySQL DDL & Delivery Documentation

**Files:**
- Create: `start.sh` (executable `chmod +x`)
- Create: `start.bat`
- Create: `docs/sql/schema-mysql.sql`
- Create: `docs/数据库设计说明.md`
- Create: `docs/部署与运行说明.md`
- Create: `docs/api-examples.http`
- Create: `README.md`
- Test: `src/test/java/com/aidept/ops/config/MysqlSchemaDdlTest.java`

**Interfaces:**
- Consumes: All entities, profiles, REST endpoints, and packaging artifacts from Tasks 1–5
- Produces:
  - `start.sh` / `start.bat`: resolves Java 17 (checking `$JAVA_HOME`, `java`, and macOS `/Library/Java/JavaVirtualMachines/temurin-17.jdk/Contents/Home`), runs `java -jar target/ops-platform-*.jar` directly if built (offline-safe), otherwise falls back to `./mvnw spring-boot:run`.
  - `docs/sql/schema-mysql.sql`: exact MySQL 8 DDL (`CREATE TABLE IF NOT EXISTS ... ENGINE=InnoDB DEFAULT CHARSET=utf8mb4`) matching all 4 JPA entities + indexes + foreign keys + column comments.
  - `docs/数据库设计说明.md`: overview, Mermaid ER diagram, complete table structure清单 (字段名、类型、长度、主键/外键、是否可空、默认值、约束/索引、业务说明) for all 4 tables, H2 & MySQL 兼容性说明.
  - `docs/部署与运行说明.md`: environment requirements (JDK 17), offline JAR one-click startup, source build with Maven Wrapper & mirror config, H2 persistence & data backup, switching to MySQL 8 profile, upload storage & file limit settings, API/Swagger access, troubleshooting.
  - `docs/api-examples.http`: ready-to-run HTTP requests & `curl` equivalents covering full category, file upload/preview/download, and system CRUD flows.
  - `README.md`: project overview, quick start, feature list, T-13 acceptance checklist & links to all docs.

- [ ] **Step 1: Write failing `MysqlSchemaDdlTest`**
  ```java
  class MysqlSchemaDdlTest {
      // Creates an isolated H2 JDBC connection in MySQL compatibility mode (MODE=MySQL;DATABASE_TO_LOWER=TRUE),
      // executes docs/sql/schema-mysql.sql via Spring ScriptUtils,
      // and asserts all 4 tables (system_category, managed_system, server_deployment, system_attachment) exist and accept valid inserts with FK checks enabled.
  }
  ```

- [ ] **Step 2: Run test to verify failure**
  - Run: `JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-17.jdk/Contents/Home ./mvnw test -Dtest=MysqlSchemaDdlTest`
  - Expected: FAIL (`docs/sql/schema-mysql.sql` not found).

- [ ] **Step 3: Author `docs/sql/schema-mysql.sql`, `start.sh`, `start.bat`, `docs/数据库设计说明.md`, `docs/部署与运行说明.md`, `docs/api-examples.http`, and `README.md`**
  - Verify column names, nullability, lengths, unique keys, and foreign keys in `docs/sql/schema-mysql.sql` and `docs/数据库设计说明.md` match the JPA `@Entity` definitions 100%.

- [ ] **Step 4: Run full test suite and build executable Fat JAR**
  - Run: `JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-17.jdk/Contents/Home ./mvnw clean package`
  - Expected: All tests pass (`Failures: 0, Errors: 0`) and `target/ops-platform-1.0.0.jar` is built.

- [ ] **Step 5: End-to-end offline JAR verification via `./start.sh`**
  - Start with `./start.sh` (using built JAR directly), confirm startup log shows port 8080, verify:
    1. Web UI `/` renders seeded data with zero broken assets;
    2. Swagger UI `/swagger-ui/index.html` loads cleanly;
    3. Create a new test system via API/UI, restart `./start.sh`, verify H2 file persistence kept the new record, then clean up test data so `./data` & `./uploads` stay crisp (or clean temporary test directories before finishing).

- [ ] **Step 6: Commit Task 6**
  - `git add` Task 6 files and commit: `docs: add startup scripts, MySQL DDL, deployment guide, DB design doc and API examples`

---

## Self-Review Checklist
- **Spec coverage:** All 9 required fields, category browsing, CRUD, dual promo video modes, local file storage + Range preview + download, H2 file persistence + MySQL 8 switch, dual-mode offline/source startup, Swagger + HTTP examples, Deployment doc, and DB Design doc (ER + table list) are mapped to Tasks 1–6.
- **Type & name consistency:** Entity names (`SystemCategory`, `ManagedSystem`, `ServerDeployment`, `SystemAttachment`), enums (`SystemStatus`, `PromoVideoType`, `AttachmentBizType`), endpoint paths (`/api/v1/categories`, `/api/v1/systems`, `/api/v1/files`), and service signatures match across all tasks.
- **Review Focus coverage:** All 5 high-risk failure modes are explicitly pinned with tests in Tasks 2, 3, and 4.
