package com.aidept.ops.config;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;

class MysqlSchemaDdlTest {

    @Test
    void testMysqlSchemaSqlExecutesCleanlyAndSupportsValidInserts() throws Exception {
        Path ddlPath = Path.of("docs/sql/schema-mysql.sql").toAbsolutePath();
        assertThat(ddlPath).exists();

        String jdbcUrl = "jdbc:h2:mem:ddl_verify_" + System.nanoTime() + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE";
        try (Connection conn = DriverManager.getConnection(jdbcUrl, "sa", "")) {
            ScriptUtils.executeSqlScript(conn, new FileSystemResource(ddlPath));

            try (Statement st = conn.createStatement()) {
                st.execute("""
                        INSERT INTO system_category (name, code, description, sort_order, created_at, updated_at)
                        VALUES ('大模型与智能体', 'LLM_AGENT', '测试分类', 10, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                        """);
                st.execute("""
                        INSERT INTO managed_system (category_id, system_code, name, status, summary, description,
                            promo_video_type, dev_owner, ops_owner, created_at, updated_at, version)
                        VALUES (1, 'AI-01', '知识库系统', 'RUNNING', '简介', '详细描述',
                            'NONE', '张三', '李四', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0)
                        """);
                st.execute("""
                        INSERT INTO server_deployment (system_id, env_name, server_ip, server_port, server_spec,
                            deploy_path, start_command, sort_order, created_at, updated_at)
                        VALUES (1, '生产环境', '10.20.1.1', '8080', '16C 64G',
                            '/opt/app', 'systemctl start app', 10, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                        """);
                st.execute("""
                        INSERT INTO system_attachment (system_id, biz_type, original_name, stored_path,
                            content_type, file_size, created_at)
                        VALUES (1, 'ARCHITECTURE', 'arch.svg', 'architecture/202611/a.svg',
                            'image/svg+xml', 512, CURRENT_TIMESTAMP)
                        """);

                try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM system_attachment WHERE system_id = 1")) {
                    assertThat(rs.next()).isTrue();
                    assertThat(rs.getInt(1)).isEqualTo(1);
                }

                st.execute("""
                        INSERT INTO sys_user (username, password_hash, display_name, role, enabled,
                            must_change_password, token_version, created_at, updated_at)
                        VALUES ('boss', '$2a$10$examplehash', '事业部负责人', 'BOSS', 1, 1, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                        """);
                try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM sys_user WHERE role = 'BOSS'")) {
                    assertThat(rs.next()).isTrue();
                    assertThat(rs.getInt(1)).isEqualTo(1);
                }

                st.execute("""
                        INSERT INTO sys_bootstrap_state (state_key, state_value, created_at)
                        VALUES ('DEMO_SEED_INITIALIZED', 'true', CURRENT_TIMESTAMP)
                        """);
                try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM sys_bootstrap_state")) {
                    assertThat(rs.next()).isTrue();
                    assertThat(rs.getInt(1)).isEqualTo(1);
                }

                // Verify ON DELETE CASCADE removes child rows
                st.execute("DELETE FROM managed_system WHERE id = 1");
                try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM server_deployment")) {
                    assertThat(rs.next()).isTrue();
                    assertThat(rs.getInt(1)).isEqualTo(0);
                }
                try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM system_attachment")) {
                    assertThat(rs.next()).isTrue();
                    assertThat(rs.getInt(1)).isEqualTo(0);
                }
            }
        }
    }
}
