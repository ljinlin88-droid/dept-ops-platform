package com.aidept.ops.dto;

import com.aidept.ops.entity.ServerDeployment;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "服务器与部署节点信息")
public record ServerDeploymentDto(
        @Schema(description = "部署节点ID（新增时可不填）")
        Long id,

        @Schema(description = "部署环境（生产环境/测试环境/预发环境/开发环境）", example = "生产环境")
        @NotBlank(message = "部署环境不能为空")
        @Size(max = 32, message = "部署环境长度不超过32字符")
        String envName,

        @Schema(description = "服务器IP或主机名", example = "10.20.11.15")
        @NotBlank(message = "服务器IP不能为空")
        @Size(max = 64, message = "服务器IP长度不超过64字符")
        String serverIp,

        @Schema(description = "服务监听端口", example = "8080")
        @Size(max = 32, message = "服务端口长度不超过32字符")
        String serverPort,

        @Schema(description = "服务器配置（CPU/内存/GPU/磁盘/系统）", example = "16C 64G / 2xA100 / Ubuntu 22.04")
        @NotBlank(message = "服务器配置不能为空")
        @Size(max = 255, message = "服务器配置长度不超过255字符")
        String serverSpec,

        @Schema(description = "应用部署路径", example = "/opt/aidept/rag-hub")
        @NotBlank(message = "部署路径不能为空")
        @Size(max = 255, message = "部署路径长度不超过255字符")
        String deployPath,

        @Schema(description = "应用启动方式或命令", example = "docker compose up -d")
        @NotBlank(message = "启动方式不能为空")
        @Size(max = 512, message = "启动方式长度不超过512字符")
        String startCommand,

        @Schema(description = "补充部署说明（日志路径、中间件依赖等）", example = "日志位于 /var/log/rag-hub")
        @Size(max = 10000, message = "补充部署说明长度不超过10000字符")
        String deployNotes,

        @Schema(description = "展示排序权重", example = "10")
        Integer sortOrder
) {
    public static ServerDeploymentDto of(ServerDeployment d) {
        return new ServerDeploymentDto(
                d.getId(),
                d.getEnvName(),
                d.getServerIp(),
                d.getServerPort(),
                d.getServerSpec(),
                d.getDeployPath(),
                d.getStartCommand(),
                d.getDeployNotes(),
                d.getSortOrder()
        );
    }
}
