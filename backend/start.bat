@echo off
chcp 65001 >nul
echo ========================================
echo    隐患排查系统 - 一键启动脚本
echo ========================================
echo.

:: 检查 Docker 是否运行
docker info >nul 2>&1
if errorlevel 1 (
    echo [错误] Docker 未启动，请先启动 Docker Desktop
    echo.
    echo 请按以下步骤操作：
    echo 1. 打开 Docker Desktop 应用
    echo 2. 等待 Docker 图标变为绿色
    echo 3. 重新运行此脚本
    echo.
    pause
    exit /b 1
)

echo [信息] Docker 已启动，开始部署系统...
echo.

:: 启动服务
echo [步骤1/3] 构建镜像（首次运行需要较长时间）...
docker-compose build

if errorlevel 1 (
    echo [错误] 镜像构建失败，请检查网络连接
    pause
    exit /b 1
)

echo.
echo [步骤2/3] 启动服务...
docker-compose up -d

if errorlevel 1 (
    echo [错误] 服务启动失败
    pause
    exit /b 1
)

echo.
echo [步骤3/3] 等待服务就绪...
timeout /t 30 /nobreak >nul

:: 检查服务状态
echo.
echo ========================================
echo    服务状态
echo ========================================
docker-compose ps

echo.
echo ========================================
echo    启动完成！
echo ========================================
echo.
echo 管理后台地址: http://localhost:8081
echo 账号: admin
echo 密码: admin123
echo.
echo 后端接口地址: http://localhost:8080
echo.
echo 如需停止服务，请运行: docker-compose down
echo.
pause
