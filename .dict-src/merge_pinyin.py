#!/usr/bin/env python3
# 合并 luna 单字/词 + rime-essay 高频词(pypinyin 注音) -> pinyin.txt
import os, re, sys
from pypinyin import lazy_pinyin

SRC = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(SRC, "..", "app", "src", "main", "assets", "dict")
CJK = re.compile(r"^[\u3400-\u4dbf\u4e00-\u9fff]+$")

merged = {}

# 1) luna 基础(已转换, weight = percent*10000)
with open(os.path.join(OUT, "pinyin.txt"), encoding="utf-8") as f:
    for line in f:
        p = line.rstrip("\n").split("\t")
        if len(p) == 3:
            merged[(p[0], p[1])] = int(p[2])
print("luna base:", len(merged), flush=True)

# 2) essay 词频表
rows = []
with open(os.path.join(SRC, "essay.txt"), encoding="utf-8") as f:
    for line in f:
        p = line.rstrip("\n").split("\t")
        if len(p) < 2:
            continue
        text = p[0]
        if not CJK.match(text) or not (1 <= len(text) <= 8):
            continue
        try:
            w = int(p[1])
        except ValueError:
            continue
        rows.append((text, w))
rows.sort(key=lambda x: -x[1])
rows = rows[:150000]
maxw = rows[0][1] if rows else 1
print("essay kept:", len(rows), "maxw:", maxw, flush=True)

for i, (text, w) in enumerate(rows):
    code = "".join(lazy_pinyin(text, errors="ignore"))
    if not code or not re.fullmatch(r"[a-z]{1,20}", code):
        continue
    nw = int(w / maxw * 1000000)
    key = (text, code)
    if merged.get(key, -1) < nw:
        merged[key] = nw
    if (i + 1) % 30000 == 0:
        print("processed", i + 1, flush=True)

with open(os.path.join(OUT, "pinyin.txt"), "w", encoding="utf-8") as f:
    for (text, code), w in merged.items():
        f.write(f"{text}\t{code}\t{w}\n")
print("merged total:", len(merged), flush=True)
print("size:", os.path.getsize(os.path.join(OUT, "pinyin.txt")), flush=True)