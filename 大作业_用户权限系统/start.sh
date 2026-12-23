#!/usr/bin/env bash
set -e
cd "$(dirname "$0")"

if ! command -v java >/dev/null 2>&1; then
  echo "[错误] 未检测到 Java 运行环境，请先在 Mac 上安装 JDK/JRE 8+（推荐 Temurin 8/11/17）："
  echo "       brew install --cask temurin@8"
  exit 1
fi

echo "[INFO] 检测到 Java："
java -version 2>&1 | head -n 2

mkdir -p data/sqlite-tmp data/tomcat-tmp

if [ ! -f "bin/com/ecust/rights/MainApplication.class" ]; then
  echo "[WARN] 未检测到编译产物 bin/，尝试自动执行 build.sh..."
  bash ./build.sh
fi

PORT="${1:-8088}"
echo "[INFO] 正在启动用户权限系统（端口 ${PORT}）..."
echo "[INFO] 浏览器访问地址: http://localhost:${PORT}/"
exec java -Dfile.encoding=UTF-8 -Dorg.sqlite.tmpdir=data/sqlite-tmp -cp "bin:lib/*" com.ecust.rights.MainApplication "$PORT"
