@echo off
chcp 65001 >nul
cd /d "%~dp0"

if not exist "data\sqlite-tmp" mkdir "data\sqlite-tmp"
if not exist "data\tomcat-tmp" mkdir "data\tomcat-tmp"

if not exist "bin\com\ecust\rights\MainApplication.class" (
    echo [WARN] 未检测到编译产物 bin\com\ecust\rights\MainApplication.class，请先执行 build.bat。
)

echo [INFO] 正在启动通用用户权限系统（RBAC）...
java -Dfile.encoding=UTF-8 -Dorg.sqlite.tmpdir=data/sqlite-tmp -cp "bin;lib/*" com.ecust.rights.MainApplication %*
pause
