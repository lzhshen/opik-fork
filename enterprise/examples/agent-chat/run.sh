#!/usr/bin/env bash
# 范例应用 agent-chat 的构建、启动和停止（本文件是范例应用新增的，不是 agentscope-java 上游代码）。
#   ./run.sh build    打包（需要 JDK 17 和 Maven）
#   ./run.sh start    后台启动，等页面能打开才返回；进程号和日志放在运行目录
#   ./run.sh stop     停止，等进程退出才返回
#   ./run.sh status   是否在运行
#
# 环境变量（括号里是默认值）：
#   OPIK_OTLP_ENDPOINT   Opik 的 OTLP 接收地址，例如 http://localhost:5173/api/v1/private/otel/v1/traces；为空时不上报
#   OPIK_API_KEY         服务账号的 Key
#   OPIK_WORKSPACE       工作区名，例如 rd-agent-platform
#   OPIK_PROJECT_NAME    项目名，例如 agent-chat
#   CHAT_PORT (8087)     聊天页面的端口
#   CHAT_RUN_DIR (本目录下的 .run)   进程号、日志和会话数据所在的目录；同时跑几个实例时各给一个
set -euo pipefail

here="$(cd "$(dirname "${0}")" && pwd)"
run_dir="${CHAT_RUN_DIR:-$here/.run}"
pid_file="$run_dir/agent-chat.pid"
log_file="$run_dir/agent-chat.log"
jar="$here/target/agent-chat.jar"
port="${CHAT_PORT:-8087}"

# Homebrew 的 openjdk@17 默认不在 PATH 上
if [ -z "${JAVA_HOME:-}" ] && [ -d /opt/homebrew/opt/openjdk@17 ]; then
  export JAVA_HOME=/opt/homebrew/opt/openjdk@17
fi
java_bin="${JAVA_HOME:+$JAVA_HOME/bin/}java"

running() { [ -f "${pid_file}" ] && kill -0 "$(cat "${pid_file}")" 2>/dev/null; }

case "${1:-}" in
  build)
    (cd "$here" && mvn -q -B -DskipTests package)
    echo "已打包：${jar}"
    ;;
  start)
    if running; then echo "已在运行，进程号 $(cat "${pid_file}")"; exit 0; fi
    [ -f "${jar}" ] || { echo "还没有打包，先运行 ${0} build" >&2; exit 1; }
    mkdir -p "$run_dir"
    CHAT_PORT="${port}" CHAT_WORKSPACE="${CHAT_WORKSPACE:-$run_dir/workspace}" \
      nohup "$java_bin" -jar "${jar}" >"${log_file}" 2>&1 &
    echo $! >"${pid_file}"
    for _ in $(seq 1 120); do
      if curl -fsS -o /dev/null "http://127.0.0.1:${port}/" 2>/dev/null; then
        echo "已启动，进程号 $(cat "${pid_file}")，页面 http://127.0.0.1:${port}，日志 ${log_file}"
        echo "链路上报：${OPIK_OTLP_ENDPOINT:-（未配置，不上报）}"
        exit 0
      fi
      running || { echo "启动失败，日志 ${log_file}：" >&2; tail -20 "${log_file}" >&2; rm -f "${pid_file}"; exit 1; }
      sleep 0.5
    done
    echo "60 秒内页面没有就绪，日志 ${log_file}" >&2
    exit 1
    ;;
  stop)
    if running; then
      pid="$(cat "${pid_file}")"
      kill "${pid}"
      for _ in $(seq 1 60); do kill -0 "${pid}" 2>/dev/null || break; sleep 0.5; done
      if kill -0 "${pid}" 2>/dev/null; then echo "30 秒内没有退出，进程号 ${pid}" >&2; exit 1; fi
      echo "已停止"
    else
      echo "没有在运行"
    fi
    rm -f "${pid_file}"
    ;;
  status)
    if running; then echo "运行中，进程号 $(cat "${pid_file}")"; else echo "未运行"; fi
    ;;
  *)
    echo "用法：${0} build|start|stop|status" >&2
    exit 2
    ;;
esac
