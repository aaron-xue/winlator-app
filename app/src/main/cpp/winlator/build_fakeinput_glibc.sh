#!/usr/bin/env bash
#
# 本地验证用：为 Winlator glibc guest 编译 libfakeinput.so（aarch64）。
#
# 这只是本地快速检查编译是否通过的工具。权威构建在 wine 仓库 CI
# （wine-10.10-custom/.github/workflows/build.yml），它会用 curl 从
# winlator-app 仓库拉取同一份源码，编译后打进 rootfs 的
# /usr/lib/libfakeinput.so。本脚本的编译参数需与该 workflow 保持一致。
#
# 为什么必须 glibc/ARM64：guest 侧 box64 跑在 glibc 下（解释器
# /lib/ld-linux-aarch64.so.1）。NDK/bionic 产物会被 glibc loader 拒绝加载，
# 导致 guest 启动即退出。
#
# 依赖：
#   sudo apt-get install g++-aarch64-linux-gnu
#
# 用法：
#   ./build_fakeinput_glibc.sh [输出目录]
#
# 默认输出到 ./build/libfakeinput.so；要对已解压的 rootfs 做冒烟测试，
# 直接指向其 lib 目录：
#   ./build_fakeinput_glibc.sh /path/to/rootfs/usr/lib
set -euo pipefail

HERE="$(cd "$(dirname "$0")" && pwd)"
CXX="${CXX:-aarch64-linux-gnu-g++}"
STRIP="${STRIP:-aarch64-linux-gnu-strip}"

SRC="$HERE/src/fakeinput.cpp"
OUT_DIR="${1:-$HERE/build}"
mkdir -p "$OUT_DIR"
OUT="$OUT_DIR/libfakeinput.so"

"$CXX" \
  -std=c++17 \
  -O2 \
  -fPIC \
  -shared \
  -fvisibility=hidden \
  -Wall -Wextra \
  -Wl,-soname,libfakeinput.so \
  -o "$OUT" \
  "$SRC" \
  -ldl -lpthread

if command -v "$STRIP" >/dev/null 2>&1; then
  "$STRIP" --strip-unneeded "$OUT"
fi

echo "Built $OUT"
file "$OUT" 2>/dev/null || true