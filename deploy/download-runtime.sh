#!/usr/bin/env bash
# 下载中间件运行时二进制到 deploy/runtime/：Nacos + Seata Server + RocketMQ（含 Seata 安全补丁 jar）
# 本脚本只负责下载；解压、软链、JVM 降配、配置与启动统一由 start-local.sh 完成（二进制缺失时会自动调用本脚本）
# 用法：./download-runtime.sh
# 提示：国内网络较慢，可自行将 URL 替换为镜像源（Seata/RocketMQ 历史版本仅 archive.apache.org 长期保留）
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
RUNTIME="$ROOT/runtime"
mkdir -p "$RUNTIME"

NACOS_VERSION=2.4.3
SEATA_VERSION=2.6.0
ROCKETMQ_VERSION=5.5.0

NACOS_URL="https://github.com/alibaba/nacos/releases/download/${NACOS_VERSION}/nacos-server-${NACOS_VERSION}.zip"
SEATA_URL="https://archive.apache.org/dist/incubator/seata/${SEATA_VERSION}/apache-seata-${SEATA_VERSION}-incubating-bin.tar.gz"
ROCKETMQ_URL="https://archive.apache.org/dist/rocketmq/${ROCKETMQ_VERSION}/rocketmq-all-${ROCKETMQ_VERSION}-bin-release.zip"

download() { # $1=url  $2=目标文件（已存在则跳过，支持断点续传）
  if [ -f "$2" ]; then
    echo ">> 已存在，跳过：$(basename "$2")"
    return
  fi
  echo ">> 下载：$1"
  curl -fL --retry 3 --retry-delay 3 -C - -o "$2.part" "$1"
  mv "$2.part" "$2"
}

download "$NACOS_URL" "$RUNTIME/nacos-server-${NACOS_VERSION}.zip"
download "$SEATA_URL" "$RUNTIME/apache-seata-${SEATA_VERSION}-incubating-bin.tar.gz"
download "$ROCKETMQ_URL" "$RUNTIME/rocketmq-all-${ROCKETMQ_VERSION}-bin-release.zip"

# Seata 安全补丁 jar：升级内嵌 spring-webmvc 5.3.39 / tomcat-embed 9.0.83（覆盖 CVE），
# 由 start-local.sh 解压官方包后统一拷贝到 seata-server/lib/
PATCH_DIR="$RUNTIME/seata-lib-patch"
mkdir -p "$PATCH_DIR"
MVN_BASE="https://repo1.maven.org/maven2"
for jar in \
  "org/springframework/spring-webmvc/5.3.39/spring-webmvc-5.3.39.jar" \
  "org/apache/tomcat/embed/tomcat-embed-core/9.0.83/tomcat-embed-core-9.0.83.jar" \
  "org/apache/tomcat/embed/tomcat-embed-el/9.0.83/tomcat-embed-el-9.0.83.jar" \
  "org/apache/tomcat/embed/tomcat-embed-websocket/9.0.83/tomcat-embed-websocket-9.0.83.jar"; do
  download "$MVN_BASE/$jar" "$PATCH_DIR/$(basename "$jar")"
done

echo ">> 完成。接下来执行 ./start-local.sh 一键启动中间件"
