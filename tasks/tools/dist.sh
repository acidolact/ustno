#!/usr/bin/env bash
# Выгружает закоммиченные исходники ветки задачи туда, где их видит Mac: dist.sh <рабочая копия> <T<номер>>
set -euo pipefail
[ $# -eq 2 ] || { echo "Использование: dist.sh <рабочая копия> <T<номер>>"; exit 2; }
copy=$1
[ -z "$(git -C "$copy" status --porcelain)" ] || { echo "В копии есть незакоммиченное"; exit 1; }
out="/workspace/ustno-keyboard/.work/dist/$2-$(git -C "$copy" rev-parse --short HEAD)"
[ ! -e "$out" ] || { echo "Уже выгружено: $out"; exit 0; }
mkdir -p "$out"
git -C "$copy" archive HEAD -- . ':(exclude)tasks' | tar -x -C "$out"
echo "$out"
