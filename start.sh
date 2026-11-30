#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd -- "$(dirname -- "$0")" && pwd)"
cd "$SCRIPT_DIR"

# 1. Resolve Java 17
if [ -z "${JAVA_HOME:-}" ]; then
  if [ -d "/Library/Java/JavaVirtualMachines/temurin-17.jdk/Contents/Home" ]; then
    export JAVA_HOME="/Library/Java/JavaVirtualMachines/temurin-17.jdk/Contents/Home"
  elif [ -x "/usr/libexec/java_home" ]; then
    DETECTED="$(/usr/libexec/java_home -v 17 2>/dev/null || true)"
    if [ -n "$DETECTED" ]; then
      export JAVA_HOME="$DETECTED"
    fi
  fi
fi

if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/java" ]; then
  JAVA_BIN="$JAVA_HOME/bin/java"
elif command -v java >/dev/null 2>&1; then
  JAVA_BIN="$(command -v java)"
else
  echo "[ERROR] 未检测到 Java 17 运行环境，请先安装 JDK 17 并配置 JAVA_HOME。" >&2
  exit 1
fi

PORT="${SERVER_PORT:-8080}"
JAR_PATH="$SCRIPT_DIR/target/ops-platform-1.0.0.jar"

echo "================================================================"
echo "  部门运维系统管理平台（人工智能事业部 · T-13）"
echo "  Java: $("$JAVA_BIN" -version 2>&1 | head -n 1)"
echo "  Web 界面:    http://localhost:${PORT}"
echo "  中文 API文档: http://localhost:${PORT}/api-docs.html"
echo "  原版 Swagger: http://localhost:${PORT}/swagger-ui.html"
echo "================================================================"

# 2. Prefer pre-built Fat JAR (works 100% offline with JDK 17 only)
if [ -f "$JAR_PATH" ]; then
  echo "[start.sh] 检测到已构建的可执行包，直接离线启动: $JAR_PATH"
  exec "$JAVA_BIN" -jar "$JAR_PATH" "$@"
fi

# 3. Fallback to Maven Wrapper from source
echo "[start.sh] 未检测到预构建 JAR，使用 Maven Wrapper 从源码启动..."
if [ "$#" -gt 0 ]; then
  exec "$SCRIPT_DIR/mvnw" spring-boot:run "-Dspring-boot.run.arguments=$*"
else
  exec "$SCRIPT_DIR/mvnw" spring-boot:run
fi
