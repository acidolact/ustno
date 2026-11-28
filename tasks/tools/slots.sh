#!/usr/bin/env bash
# Готовит три рабочие копии (слоты) для параллельных задач. Меняет git: запускает только оркестратор.
# Повторный запуск безопасен: существующие слоты не пересоздаются и их ветки не меняются.
set -euo pipefail
repo=/workspace/ustno-keyboard
base="$repo/.work"
git -C "$repo" rev-parse --verify -q main >/dev/null || { echo "Нет ветки main: выполните «Первый запуск» из PROCESS.md"; exit 1; }
mkdir -p "$base"
for n in 1 2 3; do
  slot="$base/slot$n"
  [ -e "$slot/.git" ] || git -C "$repo" worktree add --detach "$slot" main
done
git -C "$repo" worktree list
