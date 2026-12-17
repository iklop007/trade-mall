#!/usr/bin/env bash
# 重启 4 个 Seata 相关服务（新 jar：registry.conf grouplist 直连 + protobuf pin）
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
for entry in "tm-inventory" "tm-marketing" "tm-trade" "tm-payment"; do
  nohup java -Xms128m -Xmx512m -jar "$ROOT/$entry/target/$entry-1.0.0.jar" \
    > "$ROOT/deploy/runtime/service-logs/$entry.log" 2>&1 &
  echo $! > "$ROOT/deploy/runtime/service-pids/$entry.pid"
  echo "started $entry pid $(cat "$ROOT/deploy/runtime/service-pids/$entry.pid")"
done
echo "done"
