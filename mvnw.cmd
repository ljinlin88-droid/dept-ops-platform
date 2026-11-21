@echo off
setlocal enabledelayedexpansion

set "SCRIPT_DIR=%~dp0"
set "PROPS_FILE=%SCRIPT_DIR%.mvn\wrapper\maven-wrapper.properties"

for /f "tokens=1,* delims==" %%A in ('findstr /b "distributionUrl=" "%PROPS_FILE%"') do set "DIST_URL=%%B"
set "DIST_NAME=apache-maven-3.9.9"
if "%MAVEN_USER_HOME%"=="" set "MAVEN_USER_HOME=%USERPROFILE%\.m2"
set "DIST_BASE=%MAVEN_USER_HOME%\wrapper\dists\%DIST_NAME%"
set "MVN_CMD=%DIST_BASE%\%DIST_NAME%\bin\mvn.cmd"

if not exist "%MVN_CMD%" (
  if not exist "%DIST_BASE%" mkdir "%DIST_BASE%"
  echo [mvnw] Downloading %DIST_URL% ...
  powershell -NoProfile -ExecutionPolicy Bypass -Command "Invoke-WebRequest -Uri '%DIST_URL%' -OutFile '%DIST_BASE%\maven.zip'; Expand-Archive -Path '%DIST_BASE%\maven.zip' -DestinationPath '%DIST_BASE%' -Force; Remove-Item '%DIST_BASE%\maven.zip'"
)

call "%MVN_CMD%" %*
endlocal
