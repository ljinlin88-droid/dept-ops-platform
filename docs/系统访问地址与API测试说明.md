# 系统访问地址与 API 测试示例说明（T-13）

本文件对应任务书提交项 **「系统/页面地址：前端访问地址或 API 测试示例地址」**。

---

## 一、代码仓库与运行入口地址

| 项目 | 地址 | 说明 |
| :--- | :--- | :--- |
| **GitHub 源码仓库** | https://github.com/ljinlin88-droid/dept-ops-platform | 含完整前后端源码、启动脚本、自动化测试与全部交付文档 |
| **Web 登录入口（默认端口）** | `http://localhost:8080/login.html` | 本地启动后访问 `http://localhost:8080` 会自动进入登录页 |
| **中文 API 文档与调试台** | `http://localhost:8080/api-docs.html` | 100% 全中文离线接口文档，支持参数填写、文件上传与一键发送真实请求 |
| **原版 Swagger UI** | `http://localhost:8080/swagger-ui.html` | 标准 OpenAPI 3 交互式调试界面 |
| **OpenAPI 3 规范 JSON** | `http://localhost:8080/v3/api-docs` | 标准接口元数据描述 |

> 若本机 `8080` 端口被其他程序占用，可使用 `SERVER_PORT=18080 ./start.sh`（Windows：`set SERVER_PORT=18080 && start.bat`）启动，并将上述地址中的 `8080` 改为 `18080`。

---

## 二、默认体验账号（三级身份权限）

| 角色身份 | 登录账号 | 初始密码 | 可体验功能 |
| :--- | :---: | :---: | :--- |
| **Boss（超级管理员）** | `boss` | `Boss@2026` | 全部系统/分类/资料增删改查 + 顶部「账号权限」管理（新增/编辑/停用/删账号） |
| **管理员** | `admin` | `Admin@2026` | 录入/编辑/删除系统、管理分类、上传视频/PPT/架构图（不可管理账号） |
| **普通员工（只读）** | `staff` | `Staff@2026` | 分类浏览、搜索、查看详情、复制命令、看视频/架构图、下载 PPT（界面无编辑按钮，接口写操作返回 `403`） |

---

## 三、命令行快速 API 测试示例（`curl`）

> 完整可点击运行的 HTTP 请求集合另见项目内 `docs/api-examples.http`。

```bash
BASE="http://localhost:8080"

# 1. 登录并保存会话 Cookie
curl -c cookies.txt -X POST "$BASE/api/v1/auth/login" \
  -H "Content-Type: application/json" \
  -d '{"username":"boss","password":"Boss@2026"}'

# 2. 查看当前登录身份与权限
curl -b cookies.txt "$BASE/api/v1/auth/me"

# 3. 查询所有系统分类及各分类下系统数量
curl -b cookies.txt "$BASE/api/v1/categories"

# 4. 查询被管系统列表（支持按分类、状态、关键词及服务器IP组合检索）
curl -b cookies.txt "$BASE/api/v1/systems?status=RUNNING&keyword=10.20"

# 5. 查看单个系统完整运维档案（含部署信息、视频、PPT、架构图）
curl -b cookies.txt "$BASE/api/v1/systems/1"

# 6. 上传附件（bizType 支持 PROMO_VIDEO / PPT / ARCHITECTURE）
curl -b cookies.txt -X POST "$BASE/api/v1/files/upload?bizType=ARCHITECTURE" \
  -F "file=@./architecture.png"

# 7. 新增被管系统（全字段录入）
curl -b cookies.txt -X POST "$BASE/api/v1/systems" \
  -H "Content-Type: application/json" \
  -d '{
    "categoryId": 1,
    "systemCode": "AI-TEST-99",
    "name": "API测试录入系统",
    "status": "RUNNING",
    "summary": "通过接口创建的测试运维系统",
    "description": "验证全字段增删改查接口能力。",
    "promoVideoType": "NONE",
    "devOwner": "张开发",
    "opsOwner": "李运维",
    "deployments": [{
      "envName": "生产环境",
      "serverIp": "10.20.88.10",
      "serverPort": "8080",
      "serverSpec": "16C 64G / Ubuntu 22.04",
      "deployPath": "/opt/aidept/test-app",
      "startCommand": "docker compose up -d"
    }]
  }'

# 8. Boss 查看所有账号列表（换 staff/admin Cookie 调用将返回 403）
curl -b cookies.txt "$BASE/api/v1/users"
```
