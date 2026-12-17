#!/usr/bin/env bash
# 本地（无 docker）中间件一键启动：Nacos + Seata Server + RocketMQ（namesrv+broker）
# 前置：本机 MySQL（root/root，已执行 mysql/init 脚本建库）与 Redis 6379 已启动
# 用法：./start-local.sh          # 启动全部
#       ./start-local.sh stop     # 停止全部
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
RUNTIME="$ROOT/runtime"
LOG_DIR="$RUNTIME/logs"
mkdir -p "$LOG_DIR"

NACOS_ZIP="$RUNTIME/nacos-server-2.4.3.zip"
SEATA_TGZ="$RUNTIME/apache-seata-2.6.0-incubating-bin.tar.gz"
ROCKETMQ_ZIP="$RUNTIME/rocketmq-all-5.5.0-bin-release.zip"
NACOS_HOME="$RUNTIME/nacos"
SEATA_HOME="$RUNTIME/seata-server"
ROCKETMQ_HOME="$RUNTIME/rocketmq"

stop() {
  echo ">> 停止中间件..."
  for pat in "nacos.nacos" "seata-server" "mqnamesrv" "mqbroker"; do
    pkill -f "$pat" 2>/dev/null && echo "   stopped: $pat" || true
  done
  sleep 2
  echo ">> 已全部停止"
}

[ "${1:-start}" = "stop" ] && { stop; exit 0; }

# 二进制缺失时自动下载（也可手动先执行 ./download-runtime.sh）
if [ ! -f "$NACOS_ZIP" ] || [ ! -f "$SEATA_TGZ" ] || [ ! -f "$ROCKETMQ_ZIP" ]; then
  echo ">> 检测到中间件二进制缺失，开始下载..."
  bash "$ROOT/download-runtime.sh"
fi

# ---------- 1. 解压 ----------
[ -d "$NACOS_HOME" ] || { echo ">> 解压 Nacos..."; unzip -q "$NACOS_ZIP" -d "$RUNTIME"; }
[ -d "$SEATA_HOME" ] || {
  echo ">> 解压 Seata..."; mkdir -p "$RUNTIME/seata-bin";
  tar -xzf "$SEATA_TGZ" -C "$RUNTIME/seata-bin";
  SEATA_BIN_DIR="$(dirname "$(dirname "$(find "$RUNTIME/seata-bin" -name seata-server.sh | head -1)")")";
  ln -sfn "$SEATA_BIN_DIR" "$SEATA_HOME";
}
if [ ! -d "$ROCKETMQ_HOME" ]; then
  echo ">> 解压 RocketMQ...";
  [ -d "$RUNTIME/rocketmq-all-5.5.0-bin-release" ] || unzip -q "$ROCKETMQ_ZIP" -d "$RUNTIME";
  ln -sfn "$RUNTIME/rocketmq-all-5.5.0-bin-release" "$ROCKETMQ_HOME";
fi

# ---------- 1.5. Seata 安全补丁（覆盖内嵌 spring-webmvc 5.3.39 / tomcat-embed 9.0.83 的 CVE） ----------
if [ -d "$SEATA_HOME/lib" ] && ls "$ROOT/runtime/seata-lib-patch/"*.jar >/dev/null 2>&1; then
  cp "$ROOT/runtime/seata-lib-patch/"*.jar "$SEATA_HOME/lib/" && echo ">> Seata 安全补丁已应用"
fi

# ---------- 2. 降配 JVM（本机演示） ----------
sed -i '' 's/-Xms4g/-Xms256m/; s/-Xmx4g/-Xmx512m/; s/-Xmn2g/-Xmn128m/' "$ROCKETMQ_HOME/bin/runserver.sh" 2>/dev/null || sed -i 's/-Xms4g/-Xms256m/; s/-Xmx4g/-Xmx512m/; s/-Xmn2g/-Xmn128m/' "$ROCKETMQ_HOME/bin/runserver.sh"
sed -i '' 's/-Xms8g/-Xms256m/; s/-Xmx8g/-Xmx512m/; s/-Xmn4g/-Xmn128m/' "$ROCKETMQ_HOME/bin/runbroker.sh" 2>/dev/null || sed -i 's/-Xms8g/-Xms256m/; s/-Xmx8g/-Xmx512m/; s/-Xmn4g/-Xmn128m/' "$ROCKETMQ_HOME/bin/runbroker.sh"

# ---------- 3. 配置 Seata（本机 MySQL/Nacos） ----------
# 官方发行包 lib/jdbc 不含 MySQL 驱动（DB 存储模式必须），从本地 Maven 仓库补齐
if ! ls "$SEATA_HOME/lib/jdbc/" 2>/dev/null | grep -q "mysql-connector"; then
  MYSQL_DRIVER=$(find ~/.m2/repository/com/mysql/mysql-connector-j -name "mysql-connector-j-*.jar" ! -name "*sources*" ! -name "*javadoc*" | sort | tail -1)
  [ -n "$MYSQL_DRIVER" ] && cp "$MYSQL_DRIVER" "$SEATA_HOME/lib/jdbc/" && echo ">> MySQL 驱动已放入 lib/jdbc"
fi
cp "$ROOT/seata/resources/application-local.yml" "$SEATA_HOME/conf/application.yml"
echo ">> Seata 配置已写入 $SEATA_HOME/conf/application.yml"

# ---------- 4. 配置 RocketMQ broker ----------
cp "$ROOT/rocketmq/broker-local.conf" "$ROCKETMQ_HOME/conf/broker-local.conf"

# ---------- 5. 启动 Nacos ----------
if lsof -iTCP:8848 -sTCP:LISTEN >/dev/null 2>&1; then
  echo ">> Nacos 已在运行 (8848)"
else
  echo ">> 启动 Nacos (standalone)..."
  (cd "$NACOS_HOME" && nohup bin/startup.sh -m standalone > "$LOG_DIR/nacos.log" 2>&1 &)
fi

# ---------- 6. 启动 Seata Server ----------
if lsof -iTCP:8091 -sTCP:LISTEN >/dev/null 2>&1; then
  echo ">> Seata Server 已在运行 (8091)"
else
  echo ">> 启动 Seata Server (DB 模式，注册 Nacos)..."
  (cd "$SEATA_HOME" && nohup bin/seata-server.sh -p 8091 -h 127.0.0.1 > "$LOG_DIR/seata.log" 2>&1 &)
fi

# ---------- 7. 启动 RocketMQ ----------
if lsof -iTCP:9876 -sTCP:LISTEN >/dev/null 2>&1; then
  echo ">> RocketMQ namesrv 已在运行 (9876)"
else
  echo ">> 启动 RocketMQ namesrv..."
  (cd "$ROCKETMQ_HOME" && nohup sh bin/mqnamesrv > "$LOG_DIR/namesrv.log" 2>&1 &)
fi
sleep 3
if lsof -iTCP:10911 -sTCP:LISTEN >/dev/null 2>&1; then
  echo ">> RocketMQ broker 已在运行 (10911)"
else
  echo ">> 启动 RocketMQ broker..."
  (cd "$ROCKETMQ_HOME" && nohup sh bin/mqbroker -c conf/broker-local.conf > "$LOG_DIR/broker.log" 2>&1 &)
fi

# ---------- 8. 健康检查 ----------
echo ">> 等待就绪..."
for i in $(seq 1 30); do
  nacos_up=$(curl -s -o /dev/null -w "%{http_code}" --max-time 2 http://127.0.0.1:8848/nacos/actuator/health 2>/dev/null || echo 000)
  seata_up=$(lsof -iTCP:8091 -sTCP:LISTEN >/dev/null 2>&1 && echo 1 || echo 0)
  namesrv_up=$(lsof -iTCP:9876 -sTCP:LISTEN >/dev/null 2>&1 && echo 1 || echo 0)
  broker_up=$(lsof -iTCP:10911 -sTCP:LISTEN >/dev/null 2>&1 && echo 1 || echo 0)
  [ "$nacos_up" = "200" ] && [ "$seata_up" = "1" ] && [ "$namesrv_up" = "1" ] && [ "$broker_up" = "1" ] && break
  sleep 2
done
echo ">> Nacos: $nacos_up (期望 200) | Seata: $seata_up | namesrv: $namesrv_up | broker: $broker_up"
echo ">> 中间件就绪。日志目录: $LOG_DIR"
echo ">> 下一步: cd .. && ./deploy/start-services.sh"
