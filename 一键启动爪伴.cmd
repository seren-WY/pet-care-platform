@echo off
setlocal
chcp 65001 >nul
echo 正在检查爪伴数据库、后端和前端，请稍候...
"C:\Program Files\nodejs\node.exe" "C:\Users\Cranyi\Documents\Codex\2026-12-20\https-chat-deepseek-com-share-3qkn2d226a4sffjeng\outputs\PawDay-local.cjs" --launch
if errorlevel 1 goto failed
if /i "%~1"=="--test" exit /b 0
start "" "http://localhost:5173/"
exit /b 0
:failed
echo 启动失败，请查看上方提示。
if /i not "%~1"=="--test" pause
exit /b 1
