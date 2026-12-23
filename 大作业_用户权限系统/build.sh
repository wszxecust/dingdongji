#!/usr/bin/env bash
set -e
cd "$(dirname "$0")"

if ! command -v javac >/dev/null 2>&1; then
  echo "[错误] 未检测到 javac 编译器，请先安装 JDK 8+（例如：brew install --cask temurin@8）"
  exit 1
fi

mkdir -p bin
SRCS=$(mktemp)
trap 'rm -f "$SRCS"' EXIT
find src -name "*.java" | sort > "$SRCS"
echo "[INFO] 正在编译 $(wc -l < "$SRCS" | tr -d ' ') 个 Java 源文件..."
javac -encoding UTF-8 -cp "lib/*" -d bin @"$SRCS"
echo "[OK] 编译成功，输出目录: bin/"
