#!/usr/bin/env bash
# Проверки, возможные без Android SDK: check.sh <рабочая копия>
set -euo pipefail
[ $# -eq 1 ] || { echo "Использование: check.sh <рабочая копия>"; exit 2; }
cd "$1"
base=$(git merge-base main HEAD)
git diff --check "$base" -- . ':(exclude)tasks'
python3 -I - <<'PY'
import sys, xml.dom.minidom
from pathlib import Path

bad = []
for path in Path("app/src").rglob("*.xml"):
    try:
        xml.dom.minidom.parse(str(path))
    except Exception as error:
        bad.append(f"{path}: {error}")
for path in Path("app/src").rglob("AndroidManifest.xml"):
    if "android.permission.INTERNET" in path.read_text(encoding="utf-8"):
        bad.append(f"{path}: добавлено разрешение на интернет")
if bad:
    sys.exit("\n".join(bad))
PY
echo "CHECK OK (пропущено: компиляция Kotlin, тесты, сборка APK)"
