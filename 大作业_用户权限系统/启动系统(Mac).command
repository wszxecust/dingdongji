#!/usr/bin/env bash
cd "$(dirname "$0")"
chmod +x ./start.sh ./build.sh 2>/dev/null || true
exec bash ./start.sh
