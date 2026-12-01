-- ============================================================================
-- 部门运维系统管理平台（T-13）MySQL 8.x 建表脚本
-- 编码：utf8mb4 / 引擎：InnoDB
-- 与 JPA 实体（com.aidept.ops.entity.*）字段、约束、索引保持严格一致
-- ============================================================================

CREATE TABLE IF NOT EXISTS system_category (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    name        VARCHAR(64)  NOT NULL COMMENT '分类名称（唯一）',
    code        VARCHAR(64)  NOT NULL COMMENT '分类编码（唯一）',
    description VARCHAR(255) NULL COMMENT '分类说明',
    sort_order  INT          NOT NULL DEFAULT 0 COMMENT '排序权重（升序）',
    created_at  DATETIME(6)  NOT NULL COMMENT '创建时间',
    updated_at  DATETIME(6)  NOT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_system_category_name (name),
    UNIQUE KEY uk_system_category_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='运维系统分类表';

CREATE TABLE IF NOT EXISTS managed_system (
    id                BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    category_id       BIGINT       NOT NULL COMMENT '所属系统分类ID',
    system_code       VARCHAR(64)  NOT NULL COMMENT '系统编码（唯一）',
    name              VARCHAR(128) NOT NULL COMMENT '系统名称',
    status            VARCHAR(32)  NOT NULL DEFAULT 'RUNNING' COMMENT '运行状态：RUNNING/MAINTENANCE/DEPRECATED',
    summary           VARCHAR(300) NULL COMMENT '一句话简介',
    description       TEXT         NOT NULL COMMENT '功能描述',
    promo_video_type  VARCHAR(16)  NOT NULL DEFAULT 'NONE' COMMENT '宣传视频来源：NONE/LINK/UPLOAD',
    promo_video_url   VARCHAR(512) NULL COMMENT '宣传视频外链地址（LINK模式）',
    dev_owner         VARCHAR(64)  NOT NULL COMMENT '开发负责人',
    dev_owner_contact VARCHAR(128) NULL COMMENT '开发负责人联系方式',
    ops_owner         VARCHAR(64)  NOT NULL COMMENT '运维负责人',
    ops_owner_contact VARCHAR(128) NULL COMMENT '运维负责人联系方式',
    access_url        VARCHAR(512) NULL COMMENT '系统访问地址',
    repo_url          VARCHAR(512) NULL COMMENT '代码仓库地址',
    created_at        DATETIME(6)  NOT NULL COMMENT '创建时间',
    updated_at        DATETIME(6)  NOT NULL COMMENT '更新时间',
    version           BIGINT       NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    PRIMARY KEY (id),
    UNIQUE KEY uk_managed_system_code (system_code),
    KEY idx_managed_system_category (category_id),
    KEY idx_managed_system_status (status),
    KEY idx_managed_system_name (name),
    CONSTRAINT fk_managed_system_category
        FOREIGN KEY (category_id) REFERENCES system_category (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='被管运维系统主表';

CREATE TABLE IF NOT EXISTS server_deployment (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    system_id     BIGINT       NOT NULL COMMENT '所属系统ID',
    env_name      VARCHAR(32)  NOT NULL COMMENT '部署环境（生产环境/测试环境/预发环境/开发环境）',
    server_ip     VARCHAR(64)  NOT NULL COMMENT '服务器IP或主机名',
    server_port   VARCHAR(32)  NULL COMMENT '服务监听端口',
    server_spec   VARCHAR(255) NOT NULL COMMENT '服务器硬件与系统配置（CPU/内存/GPU/磁盘/OS）',
    deploy_path   VARCHAR(255) NOT NULL COMMENT '应用部署路径',
    start_command VARCHAR(512) NOT NULL COMMENT '应用启动方式或命令',
    deploy_notes  TEXT         NULL COMMENT '补充部署说明（日志路径、中间件依赖等）',
    sort_order    INT          NOT NULL DEFAULT 0 COMMENT '排序权重（升序）',
    created_at    DATETIME(6)  NOT NULL COMMENT '创建时间',
    updated_at    DATETIME(6)  NOT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_server_deployment_system (system_id),
    KEY idx_server_deployment_ip (server_ip),
    CONSTRAINT fk_server_deployment_system
        FOREIGN KEY (system_id) REFERENCES managed_system (id)
        ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='服务器与部署信息表';

CREATE TABLE IF NOT EXISTS system_attachment (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    system_id     BIGINT       NULL COMMENT '所属系统ID（上传未保存绑定前可为空）',
    biz_type      VARCHAR(32)  NOT NULL COMMENT '资料类型：PROMO_VIDEO/PPT/ARCHITECTURE',
    original_name VARCHAR(255) NOT NULL COMMENT '原始文件名',
    stored_path   VARCHAR(512) NOT NULL COMMENT '相对上传根目录的本地存储路径',
    content_type  VARCHAR(128) NULL COMMENT 'MIME类型',
    file_size     BIGINT       NOT NULL COMMENT '文件大小（字节）',
    created_at    DATETIME(6)  NOT NULL COMMENT '上传时间',
    PRIMARY KEY (id),
    KEY idx_system_attachment_system_biz (system_id, biz_type),
    CONSTRAINT fk_system_attachment_system
        FOREIGN KEY (system_id) REFERENCES managed_system (id)
        ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统附件资源表（宣传视频/汇报PPT/架构图）';

CREATE TABLE IF NOT EXISTS sys_user (
    id                   BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    username             VARCHAR(64)  NOT NULL COMMENT '登录账号（唯一）',
    password_hash        VARCHAR(128) NOT NULL COMMENT 'BCrypt 加密密码哈希',
    display_name         VARCHAR(64)  NOT NULL COMMENT '显示姓名',
    role                 VARCHAR(32)  NOT NULL COMMENT '角色：BOSS(老板)/ADMIN(管理员)/STAFF(普通员工)',
    enabled              TINYINT(1)   NOT NULL DEFAULT 1 COMMENT '账号是否启用（1启用/0停用）',
    must_change_password TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '首次登录或重置后是否强制改密（1是/0否）',
    token_version        BIGINT       NOT NULL DEFAULT 0 COMMENT '会话凭证版本号（改密/重置/停用时递增，旧会话立即失效）',
    created_at           DATETIME(6)  NOT NULL COMMENT '创建时间',
    updated_at           DATETIME(6)  NOT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_user_username (username),
    KEY idx_sys_user_role (role)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统账号与角色权限表';

CREATE TABLE IF NOT EXISTS sys_bootstrap_state (
    state_key   VARCHAR(64)  NOT NULL COMMENT '初始化状态键',
    state_value VARCHAR(255) NOT NULL COMMENT '初始化状态值',
    created_at  DATETIME(6)  NOT NULL COMMENT '记录创建时间',
    PRIMARY KEY (state_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统首次初始化标记表（防止清空演示数据后重启重复灌入）';
