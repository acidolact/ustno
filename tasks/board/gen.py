#!/usr/bin/env python3
"""Строит доску процесса: python3 gen.py [--watch]. Только читает бэклог, папки задач и git."""

import datetime
import html
import json
import os
import re
import subprocess
import sys
import time
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
REPO = Path("/workspace/ustno-keyboard")
SLOTS = Path("/workspace/ustno-keyboard/.work")
OUT = HERE / "index.html"
E = html.escape


def read(path):
    try:
        return path.read_text(encoding="utf-8")
    except OSError:
        return ""


def git(where, *args):
    run = subprocess.run(["git", "--no-optional-locks", "-C", str(where), *args], capture_output=True, text=True)
    return run.stdout.strip()


def backlog():
    tasks, ideas, section = [], [], ""
    for line in read(ROOT / "BACKLOG.md").splitlines():
        if line.startswith("## "):
            section = line[3:]
        cells = [c.strip() for c in line.strip().strip("|").split("|")]
        if not line.startswith("|") or not cells[0].isdigit():
            continue
        if section.startswith("Задачи"):
            tasks.append({"n": int(cells[0]), "title": cells[1], "status": cells[2]})
        elif section.startswith("Идеи"):
            ideas.append({"n": int(cells[0]), "title": cells[1]})
    return tasks, ideas


def verdict(text):
    found = re.search(r"НА ДОРАБОТКУ|ОТКЛОНЕНО: ?реализация|ОТКЛОНЕНО: ?спека|ОТКЛОНЕНО|ПРИНЯТО|БЛОКЕР", text[:700])
    return found.group(0) if found else ""


def work_items(statuses):
    merged = set(re.findall(r"Merge branch '(task/[^']+)'", git(REPO, "log", "main", "--format=%s")))
    items = []
    for folder in sorted((ROOT / "work").iterdir()):
        task = read(folder / "task.md")
        if not task:
            continue
        part = re.search(r"относятся к \*\*(T[\w-]+)\*\*", task)
        ident = part.group(1) if part else re.match(r"T\d+[a-z]?(-\d+)?", folder.name).group(0)
        title = task.splitlines()[0].lstrip("# ").split(". ", 1)[-1]
        branch = re.search(r"task/[A-Za-z0-9-]+", task)
        events = []
        for file in folder.glob("*.md"):
            kind = re.match(r"(spec|critique|report|acceptance)(?:-(\d+))?\.md", file.name)
            if kind:
                events.append((file.stat().st_mtime, kind.group(1), kind.group(2), verdict(read(file))))
        events.sort()
        node, path = "спека", []
        for stamp, kind, number, said in events:
            if kind == "spec":
                node, label = "критика", "спека"
            elif kind == "critique":
                node = "реализация" if said == "ПРИНЯТО" else "спека"
                label = f"критика {number}: {said.lower()}"
            elif kind == "report":
                node = "приемка"
                label = f"реализация {number}"
            else:
                node = "слияние" if said == "ПРИНЯТО" else "реализация" if "реализация" in said else "спека"
                label = f"приемка {number}: {said.lower()}"
            path.append((stamp, label))
        number = int(re.match(r"T0*(\d+)", ident).group(1))
        if branch and branch.group(0) in merged:
            node = "в main"
        elif statuses.get(number, "") in ("ждет владельца", "ждет сборки"):
            node = statuses[number]
        items.append({"id": ident, "n": number, "title": title, "node": node, "path": path})
    # Общая постановка, разделенная на части, сама по конвейеру не идет.
    return [i for i in items if i["path"] or not any(o["id"].startswith(i["id"] + "-") for o in items)]


def box(x, y, w, h, text, cls="node", sub=""):
    middle = y + h / 2 + (-3 if sub else 4)
    out = f'<rect class="{cls}" x="{x}" y="{y}" width="{w}" height="{h}" rx="8"/>'
    out += f'<text class="t" x="{x + w / 2}" y="{middle}">{E(text)}</text>'
    if sub:
        out += f'<text class="s" x="{x + w / 2}" y="{middle + 15}">{E(sub)}</text>'
    return out


def svg(width, height, body):
    head = (
        '<defs><marker id="a" viewBox="0 0 8 8" refX="7" refY="4" markerWidth="7" markerHeight="7" orient="auto">'
        '<path class="head" d="M0 0L8 4L0 8z"/></marker></defs>'
    )
    return f'<div class="scroll"><svg viewBox="0 0 {width} {height}" width="{width}" height="{height}">{head}{body}</svg></div>'


def pipeline_svg(spec, items):
    nodes = spec["nodes"]
    W, GAP, TOP = 128, 46, 30
    pos = {n["id"]: 10 + i * (W + GAP) for i, n in enumerate(nodes)}
    body, depth = "", 0
    for edge in spec["edges"]:
        a, b = pos[edge["from"]], pos[edge["to"]]
        if b > a:
            body += f'<path class="edge" d="M{a + W} {TOP + 22}H{b - 2}"/>'
            body += f'<text class="l" x="{(a + W + b) / 2}" y="{TOP - 8}">{E(edge["label"])}</text>'
        else:
            depth += 1
            low = TOP + 44 + depth * 24
            start, end = a + W * 0.35 + depth * 7, b + W * 0.8 - depth * 9
            body += f'<path class="edge back" d="M{start} {TOP + 44}V{low}H{end}V{TOP + 46}"/>'
            body += f'<text class="l" x="{(start + end) / 2}" y="{low - 4}">{E(edge["label"])}</text>'
    chips_top = TOP + 44 + depth * 24 + 22
    tallest = 0
    for node in nodes:
        x = pos[node["id"]]
        here = [i for i in items if i["node"] == node["id"]]
        active = here and node["id"] not in ("в main", "ждет владельца")
        body += box(x, TOP, W, 44, node["id"], "node on" if active else "node", node["agent"].replace("kbd-", ""))
        for row, item in enumerate(here):
            cls = "chip done" if node["id"] == "в main" else "chip wait" if node["id"] == "ждет владельца" else "chip run"
            body += f'<g><title>{E(item["title"])}</title>' + box(x + 14, chips_top + row * 30, W - 28, 24, item["id"], cls) + "</g>"
        tallest = max(tallest, len(here))
    return svg(10 + len(nodes) * (W + GAP), chips_top + max(tallest, 1) * 30 + 8, body)


def row_svg(names, notes, active, W=118, GAP=24):
    body = ""
    for i, name in enumerate(names):
        x = 10 + i * (W + GAP)
        if i:
            body += f'<path class="edge" d="M{x - GAP} 32H{x - 2}"/>'
        body += box(x, 8, W, 48, name, "node on" if name in active else "node", notes.get(name, ""))
    return svg(10 + len(names) * (W + GAP), 66, body)


def clock(stamp):
    return datetime.datetime.fromtimestamp(stamp, datetime.timezone.utc).strftime("%H:%M")


def page():
    process = json.loads(read(HERE / "process.json"))
    tasks, ideas = backlog()
    items = work_items({t["n"]: t["status"] for t in tasks})
    wave_files = sorted((ROOT / "waves").glob("W*.md"))
    wave = read(wave_files[-1]) if wave_files else ""
    wave_name = wave.splitlines()[0].lstrip("# ") if wave else "Волны нет"
    state = re.search(r"^Статус: (.*)$", wave, re.M)
    state = state.group(1).replace("**", "").split(" Оркестратор")[0] if state else ""
    ahead = git(REPO, "rev-list", "--count", "origin/main..main") or "?"
    moving = [i for i in items if i["node"] not in ("в main", "ждет владельца", "ждет сборки")]
    queued = sum(t["status"] == "очередь" for t in tasks)
    notes = {
        "бэклог": f"в очереди: {queued}",
        "конвейер задач": f"в работе: {len(moving)}",
        "слияние": f"в main: {sum(i['node'] == 'в main' for i in items)}",
        "push": f"не отправлено: {ahead}",
    }
    active = {"конвейер задач"} if moving else set()
    out = [f"<h1>{E(wave_name)}</h1><p>{E(state)} Обновлено {clock(time.time())} UTC.</p>"]
    out.append("<h2>Конвейер задачи</h2>" + pipeline_svg(process["pipeline"], items))
    out.append("<h2>Оркестратор</h2>" + row_svg(process["orchestrator"], notes, active))
    cells = []
    for n in (1, 2, 3):
        branch = git(SLOTS / f"slot{n}", "branch", "--show-current") or "свободен"
        cells.append(f"<li><b>slot{n}</b>: {E(branch)}</li>")
    out.append("<ul>" + "".join(cells) + "</ul><h2>Исполнители</h2>")
    for agent in process["agents"]:
        here = ", ".join(i["id"] for i in moving if i["node"] == agent["node"]) or "нет задач"
        out.append(f'<h3>{E(agent["title"])} <small>{E(agent["model"])} · сейчас: {E(here)}</small></h3>')
        out.append(row_svg(agent["steps"], {}, set(), W=190))
    out.append("<h2>Путь задач (время UTC)</h2><table>")
    for item in sorted(items, key=lambda i: (i["node"] == "в main", i["id"])):
        path = " → ".join(f"{E(label)} <small>{clock(stamp)}</small>" for stamp, label in item["path"]) or "спека пишется"
        out.append(f'<tr><th>{E(item["id"])}</th><td>{E(item["title"])}<br>{path}</td><td>{E(item["node"])}</td></tr>')
    out.append("</table><h2>Бэклог</h2><table>")
    for task in tasks:
        out.append(f'<tr><th>{task["n"]}</th><td>{E(task["title"])}</td><td>{E(task["status"])}</td></tr>')
    for idea in ideas:
        out.append(f'<tr class="idea"><th>{idea["n"]}</th><td>{E(idea["title"])}</td><td>идея</td></tr>')
    out.append("</table>")
    return TEMPLATE.replace("BODY", "".join(out))


TEMPLATE = """<!doctype html><html lang="ru"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1"><meta http-equiv="refresh" content="15">
<title>Доска процесса</title><style>
:root{--bg:#fff;--fg:#1c2024;--dim:#6b737c;--line:#c9d0d8;--box:#f5f7f9;--run:#dbeafe;--runl:#2563eb;--ok:#dcfce7;--wait:#fef3c7}
@media (prefers-color-scheme:dark){:root{--bg:#14171a;--fg:#e6e9ec;--dim:#98a2ad;--line:#3a424b;--box:#1e2329;--run:#1e3a5f;--runl:#60a5fa;--ok:#14432a;--wait:#4a3a10}}
body{background:var(--bg);color:var(--fg);font:14px/1.5 system-ui,sans-serif;margin:24px}
h1{font-size:20px;margin:0}h2{font-size:16px;margin:28px 0 8px}h3{font-size:14px;margin:14px 0 4px}small{color:var(--dim);font-weight:normal}
.scroll{overflow-x:auto}svg{display:block}text{fill:var(--fg);text-anchor:middle;font:12px system-ui,sans-serif}
.s,.l{fill:var(--dim);font-size:10.5px}.node{fill:var(--box);stroke:var(--line)}.on{stroke:var(--runl);stroke-width:2}
.chip{stroke:var(--line)}.run{fill:var(--run);stroke:var(--runl)}.done{fill:var(--ok)}.wait{fill:var(--wait)}
.edge{fill:none;stroke:var(--dim);marker-end:url(#a)}.back{stroke-dasharray:4 3}.head{fill:var(--dim)}
table{border-collapse:collapse;width:100%}th,td{border-top:1px solid var(--line);padding:6px 8px;text-align:left;vertical-align:top}.idea{color:var(--dim)}
</style></head><body>BODY</body></html>"""


def build():
    temp = OUT.with_suffix(".tmp")
    temp.write_text(page(), encoding="utf-8")
    os.replace(temp, OUT)


if __name__ == "__main__":
    build()
    print("OK", OUT)
    while "--watch" in sys.argv:
        time.sleep(15)
        try:
            build()
        except Exception as error:  # файл мог меняться в эту секунду: попробуем снова
            print("пропуск:", error, file=sys.stderr)
