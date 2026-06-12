#!/bin/bash
# ──────────────────────────────────────────────────────────────────────────────
#  RBU Bank ATM Simulation — Build & Run Script
#  Usage: bash run.sh
# ──────────────────────────────────────────────────────────────────────────────

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"

OUT_DIR="out"
SRC_DIR="src"

echo ""
echo "  ╔══════════════════════════════════════╗"
echo "  ║   RBU Bank ATM — Build System        ║"
echo "  ╚══════════════════════════════════════╝"
echo ""

# ── Ensure output directory exists ───────────────────────────────────────────
mkdir -p "$OUT_DIR"
mkdir -p "logs"

# ── Compile ───────────────────────────────────────────────────────────────────
echo "  [1/2] Compiling Java sources..."
if javac -d "$OUT_DIR" -encoding UTF-8 "$SRC_DIR"/atm/*.java; then
    echo "  ✔  Compilation successful."
else
    echo "  ✖  Compilation failed. Please check your Java installation (requires Java 11+)."
    exit 1
fi

echo ""

# ── Run ───────────────────────────────────────────────────────────────────────
echo "  [2/2] Starting ATM Simulation..."
echo ""
java -cp "$OUT_DIR" \
     -Dfile.encoding=UTF-8 \
     -Duser.dir="$SCRIPT_DIR" \
     atm.Main

echo ""
echo "  [ATM] Session terminated."
