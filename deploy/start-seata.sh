#!/usr/bin/env bash
# 单独启动 Seata Server（file+DB 模式，注册 Nacos SEATA_GROUP）
set -euo pipefail
ROOT="$(cd "$(dirname "$0")" && pwd)"
SEATA_HOME="$ROOT/runtime/seata-server"
[ -d "$SEATA_HOME" ] || { echo "先执行 ./start-local.sh 初始化"; exit 1; }
nohup "$SEATA_HOME/bin/seata-server.sh" > "$ROOT/runtime/logs/seata.log" 2>&1 &
echo "seata started pid $!"
