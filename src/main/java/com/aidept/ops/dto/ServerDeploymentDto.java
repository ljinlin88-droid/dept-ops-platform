package com.aidept.ops.dto;

import com.aidept.ops.entity.ServerDeployment;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ServerDeploymentDto(
        Long id,

        @NotBlank(message = "部署环境不能为空")
        @Size(max = 32, message = "部署环境长度不超过32字符")
        String envName,

        @NotBlank(message = "服务器IP不能为空")
        @Size(max = 64, message = "服务器IP长度不超过64字符")
        String serverIp,

        @Size(max = 32, message = "服务端口长度不超过32字符")
        String serverPort,

        @NotBlank(message = "服务器配置不能为空")
        @Size(max = 255, message = "服务器配置长度不超过255字符")
        String serverSpec,

        @NotBlank(message = "部署路径不能为空")
        @Size(max = 255, message = "部署路径长度不超过255字符")
        String deployPath,

        @NotBlank(message = "启动方式不能为空")
        @Size(max = 512, message = "启动方式长度不超过512字符")
        String startCommand,

        String deployNotes,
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
