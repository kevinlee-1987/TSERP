@echo off
chcp 65001 >nul
setlocal
title TSERP 一键启动
cd /d "%~dp0"

echo ========================================
echo    TSERP 一键启动
echo ========================================
echo.

REM --- Maven 不在 PATH，用绝对路径；找不到则退回 PATH 里的 mvn ---
set "MVN=C:\Users\JAN\tools\apache-maven-3.9.9\bin\mvn.cmd"
if not exist "%MVN%" set "MVN=mvn"

REM --- 确保 pnpm(npm 全局目录)在 PATH，防某些环境下找不到 ---
set "PATH=%APPDATA%\npm;%PATH%"

REM --- 1/3 依赖：MySQL + Redis (docker，--wait 等健康) ---
echo [1/3] 启动 MySQL + Redis (docker compose)...
docker compose up -d --wait mysql redis
if errorlevel 1 (
  echo    !! docker 启动失败 —— 请先打开 Docker Desktop 再重试
  pause
  exit /b 1
)
echo    OK：MySQL 3306 / Redis 6382
echo.

REM --- 2/3 后端 8080（已在跑则跳过）---
netstat -ano | findstr ":8080" | findstr LISTENING >nul
if not errorlevel 1 (
  echo [2/3] 后端已在运行（8080），跳过
) else (
  echo [2/3] 启动后端 tserp-server（新窗口，首次编译约 15-30s）...
  start "TSERP-Server" /d "%~dp0tserp" cmd /k ""%MVN%" spring-boot:run -pl tserp-server"
)
echo.

REM --- 3/3 前端 5173（已在跑则跳过）---
netstat -ano | findstr ":5173" | findstr LISTENING >nul
if not errorlevel 1 (
  echo [3/3] 前端已在运行（5173），跳过
) else (
  echo [3/3] 启动前端 tserp-admin（新窗口）...
  start "TSERP-Admin" /d "%~dp0tserp-admin" cmd /k "pnpm dev"
)
echo.

echo ========================================
echo    前端后台：http://localhost:5173     账号 admin / admin123
echo    接口文档：http://localhost:8080/doc.html
echo ========================================
echo    后端/前端在各自新窗口里启动，稍候片刻。
echo    12 秒后自动打开浏览器...
echo.

timeout /t 12 >nul
start "" http://localhost:5173
endlocal
