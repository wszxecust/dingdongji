@echo off
chcp 65001 >nul
setlocal
cd /d "%~dp0"

echo [INFO] 正在检测 JDK 编译环境...
where javac >nul 2>nul
if errorlevel 1 (
    echo [ERROR] 未检测到 javac 命令。请在已安装 JDK 8 的环境中运行此脚本，或将 JDK\bin 加入系统 PATH。
    pause
    exit /b 1
)

javac -version
if not exist "bin" mkdir "bin"
if not exist "data" mkdir "data"

set "SOURCES_FILE=data\_sources.txt"
type nul > "%SOURCES_FILE%"

for %%d in (. utility model dao service filter controller) do call :collect_pkg "%%d"

echo [INFO] 正在使用 UTF-8 编码编译全部 Java 源码至 bin\ ...
javac -encoding UTF-8 -cp "lib/*" -d bin "@%SOURCES_FILE%"
set "BUILD_RC=%ERRORLEVEL%"

del /q "%SOURCES_FILE%" >nul 2>nul

if not "%BUILD_RC%"=="0" (
    echo [ERROR] 编译失败，错误码: %BUILD_RC%
    pause
    exit /b %BUILD_RC%
)

echo [SUCCESS] 编译完成！可执行 start.bat 启动服务。
endlocal
exit /b 0

:collect_pkg
set "PKG_DIR=%~1"
if "%PKG_DIR%"=="." (
    for %%f in ("src\com\ecust\rights\*.java") do echo src/com/ecust/rights/%%~nxf>>"%SOURCES_FILE%"
) else (
    for %%f in ("src\com\ecust\rights\%PKG_DIR%\*.java") do echo src/com/ecust/rights/%PKG_DIR%/%%~nxf>>"%SOURCES_FILE%"
)
goto :eof
