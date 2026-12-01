# 部门运维系统管理平台（T-13）

面向人工智能事业部内部使用的长期运维系统管理与项目交接平台，集中收纳并维护部门已开发系统的功能说明、宣传视频、汇报 PPT、系统架构图、多环境服务器配置与部署信息，以及开发/运维负责人档案。

---

## 核心特性

- **Java 17 + Spring Boot 3 单端口一体化**：内嵌离线现代 Web 界面与完整 RESTful API，不依赖任何外网 CDN，部门纯内网环境零报错运行。
- **开箱即用 + 平滑切 MySQL 8**：默认使用 H2 文件模式持久化（数据存于 `./data/`，重启不丢）并自动灌入 4 组人工智能事业部示例系统；附带 `application-mysql.yml` 与标准建表脚本，可一键切换至 MySQL 8。
- **完整覆盖全部运维交接字段**：
  - 按系统分类浏览、分类独立管理（带非空删除保护）
  - 系统名称、编码、状态、简介、详细功能描述、开发/运维负责人及联系方式
  - 多环境/多节点服务器信息（环境、IP、端口、硬件配置）与部署信息（部署路径、启动方式、备注），详情页支持 IP/路径/命令一键复制
  - 宣传视频双模式（支持填写内网/外链 URL 或本地上传并在网页内通过 HTTP Range 分片拖动播放）
  - 架构图多图上传、全屏缩放灯箱预览与下载
  - 汇报 PPT 多份上传与保留原始中文文件名下载
- **三级账号与角色权限体系**：内置账号密码登录（BCrypt 加密 + HttpOnly 会话），支持 **Boss（全权限 + 账号管理）**、**管理员（系统与分类增删改）**、**普通员工（只读查阅与下载）**，前端按角色隐藏按钮且后端接口强制拦截（401/403）。
- **完善接口文档与测试覆盖**：内置全中文离线 API 文档与调试台（`/api-docs.html`）、Swagger UI、HTTP/curl 调用示例文件及自动化单元/集成测试套件。

---

## 一键启动

确保本机已安装 **Java 17**，在项目根目录执行：

```bash
# macOS / Linux
./start.sh

# 若 8080 端口被占用，可指定端口：
SERVER_PORT=18080 ./start.sh

# Windows
start.bat
```

启动完成后打开浏览器访问：
- **平台主页（自动跳转登录页）**：`http://localhost:8080`（首次启动请查看终端日志获取随机生成的 `boss` 初始密码，或提前设置环境变量 `OPS_INIT_BOSS_PASSWORD`，首次登录需强制修改密码）
- **中文 API 文档与调试台（需登录）**：`http://localhost:8080/api-docs.html`
- **原版 Swagger UI（需登录）**：`http://localhost:8080/swagger-ui.html`

> 详细部署、打包、环境变量与切换 MySQL 8 说明见 [docs/部署与运行说明.md](docs/部署与运行说明.md)。

---

## 交付物清单（对应任务书 T-13 自检项）

| 序号 | 任务书交付项 | 对应位置 |
| :---: | :--- | :--- |
| 1 | 可运行的后端服务代码（Java 17 + Spring Boot） | `src/main/java/com/aidept/ops/**`、`pom.xml`、`./mvnw`、`start.sh` / `start.bat` |
| 2 | 前端访问界面与 API 测试示例 | Web 界面 `http://localhost:8080`、中文 API 调试台 `/api-docs.html`、[docs/系统访问地址与API测试说明.md](docs/系统访问地址与API测试说明.md)、[docs/api-examples.http](docs/api-examples.http) |
| 3 | 系统部署和运行说明文档 | [docs/部署与运行说明.md](docs/部署与运行说明.md) |
| 4 | 数据库设计说明（含 ER 图与表结构清单） | [docs/数据库设计说明.md](docs/数据库设计说明.md) & [docs/sql/schema-mysql.sql](docs/sql/schema-mysql.sql) |
| 5 | 项目完成情况与功能总结（含 Boss 权限系统） | [docs/项目完成情况与交付总结.md](docs/项目完成情况与交付总结.md) |
| 6 | 验收意见整改与复验说明 | [docs/验收意见修改与复验说明.md](docs/验收意见修改与复验说明.md) |
