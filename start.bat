@echo off
chcp 65001 >nul
setlocal

set "SCRIPT_DIR=%~dp0"
cd /d "%SCRIPT_DIR%"

if "%SERVER_PORT%"=="" set "SERVER_PORT=8080"
set "JAR_PATH=%SCRIPT_DIR%target\ops-platform-1.0.0.jar"

set "JAVA_BIN="
if not "%JAVA_HOME%"=="" (
  if exist "%JAVA_HOME%\bin\java.exe" set "JAVA_BIN=%JAVA_HOME%\bin\java.exe"
)
if "%JAVA_BIN%"=="" (
  where java >nul 2>nul
  if errorlevel 1 (
    echo [ERROR] 未检测到 Java 17 运行环境，请先安装 JDK 17 并配置 JAVA_HOME。
    exit /b 1
  )
  set "JAVA_BIN=java"
)

echo ================================================================
echo   部门运维系统管理平台（人工智能事业部 · T-13）
echo   Web 界面:    http://localhost:%SERVER_PORT%
echo   中文 API文档: http://localhost:%SERVER_PORT%/api-docs.html
echo   原版 Swagger: http://localhost:%SERVER_PORT%/swagger-ui.html
echo ================================================================

if exist "%JAR_PATH%" (
  echo [start.bat] 检测到已构建的可执行包，直接离线启动: %JAR_PATH%
  "%JAVA_BIN%" -jar "%JAR_PATH%" %*
  exit /b %errorlevel%
)

echo [start.bat] 未检测到预构建 JAR，使用 Maven Wrapper 从源码启动...
if "%~1"=="" (
  call "%SCRIPT_DIR%mvnw.cmd" spring-boot:run
) else (
  call "%SCRIPT_DIR%mvnw.cmd" spring-boot:run "-Dspring-boot.run.arguments=%*"
)
endlocal
