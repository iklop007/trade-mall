#!/usr/bin/env bash
# 微服务一键启动/停止（本地无 docker）：
#   ./start-services.sh          # 构建 jar（如需）+ 按依赖顺序启动 7 服务 + 网关
#   ./start-services.sh stop     # 停止全部服务
# 前置：MySQL/Redis 已启动，deploy/start-local.sh 已启动中间件
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
LOG_DIR="$ROOT/deploy/runtime/service-logs"
PID_DIR="$ROOT/deploy/runtime/service-pids"
mkdir -p "$LOG_DIR" "$PID_DIR"

# 端口 → 模块 映射（按依赖顺序）
SERVICES=(
  "8081:tm-user"
  "8082:tm-product"
  "8083:tm-inventory"
  "8084:tm-cart"
  "8085:tm-marketing"
  "8086:tm-trade"
  "8087:tm-payment"
  "8080:tm-gateway"
)

stop() {
  echo ">> 停止微服务..."
  for entry in "${SERVICES[@]}"; do
    pid_file="$PID_DIR/${entry%%:*}.pid"
    if [ -f "$pid_file" ]; then
      kill "$(cat "$pid_file")" 2>/dev/null && echo "   stopped: ${entry##*:}" || true
      rm -f "$pid_file"
    fi
  done
  sleep 2
  echo ">> 已全部停止"
}

[ "${1:-start}" = "stop" ] && { stop; exit 0; }

# ---------- 构建（跳过测试） ----------
if [ ! -f "$ROOT/tm-trade/target/tm-trade-1.0.0.jar" ] || [ "${FORCE_BUILD:-0}" = "1" ]; then
  echo ">> 构建全部模块..."
  (cd "$ROOT" && mvn -B -q -DskipTests package)
fi

# ---------- 启动 ----------
for entry in "${SERVICES[@]}"; do
  port="${entry%%:*}"; module="${entry##*:}"
  if lsof -iTCP:$port -sTCP:LISTEN >/dev/null 2>&1; then
    echo ">> $module 已在运行 ($port)"
    continue
  fi
  jar="$ROOT/$module/target/$module-1.0.0.jar"
  [ -f "$jar" ] || { echo "!! 缺少 $jar，请先构建"; exit 1; }
  echo ">> 启动 $module (:$port)..."
  nohup java -Xms128m -Xmx512m -jar "$jar" > "$LOG_DIR/$module.log" 2>&1 &
  echo $! > "$PID_DIR/$module.pid"
  # 等待健康
  for i in $(seq 1 60); do
    code=$(curl -s -o /dev/null -w "%{http_code}" --max-time 2 "http://127.0.0.1:$port/actuator/health" 2>/dev/null || echo 000)
    [ "$code" = "200" ] && { echo "   $module UP"; break; }
    sleep 2
  done
  [ "${code:-000}" = "200" ] || echo "   !! $module 未在预期时间内就绪，查看 $LOG_DIR/$module.log"
done

echo ">> 全部服务启动完成。网关: http://localhost:8080  | 日志: $LOG_DIR"
