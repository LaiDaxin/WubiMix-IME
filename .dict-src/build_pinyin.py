#!/usr/bin/env python3
# 从零构建简体拼音词库: luna(单字/词,繁转简) + essay(繁转简,词频聚合) + pypinyin 注音
import os, re
from pypinyin import lazy_pinyin
from opencc import OpenCC

SRC = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(SRC, "..", "app", "src", "main", "assets", "dict")
os.makedirs(OUT, exist_ok=True)
cc = OpenCC("t2s")
CJK = re.compile(r"^[\u3400-\u4dbf\u4e00-\u9fff]+$")

merged = {}

def put(text, code, w):
    key = (text, code)
    if merged.get(key, -1) < w:
        merged[key] = w

# 1) luna: text \t pinyin(带空格) \t weight%
started = False
n = 0
with open(os.path.join(SRC, "luna_pinyin.dict.yaml"), encoding="utf-8") as f:
    for line in f:
        line = line.rstrip("\n")
        if not started:
            if line.strip() == "...":
                started = True
            continue
        if not line or line.startswith("#"):
            continue
        p = line.split("\t")
        if len(p) < 2:
            continue
        text = cc.convert(p[0].strip())
        code = re.sub(r"[^a-z]", "", p[1].strip().lower())
        if not text or not code or len(code) > 20:
            continue
        w = 0
        if len(p) >= 3:
            try:
                w = int(float(p[2].rstrip("%")) * 10000)
            except ValueError:
                w = 0
        put(text, code, w)
        n += 1
print("luna entries:", n, flush=True)

# 2) essay: 繁转简后按简体词聚合词频(求和)
agg = {}
with open(os.path.join(SRC, "essay.txt"), encoding="utf-8") as f:
    for line in f:
        p = line.rstrip("\n").split("\t")
        if len(p) < 2:
            continue
        raw = p[0]
        if not CJK.match(raw) or not (1 <= len(raw) <= 8):
            continue
        try:
            w = int(p[1])
        except ValueError:
            continue
        text = cc.convert(raw)
        if not CJK.match(text):
            continue
        agg[text] = agg.get(text, 0) + w
rows = sorted(agg.items(), key=lambda x: -x[1])[:150000]
maxw = rows[0][1] if rows else 1
print("essay simplified words:", len(agg), "kept:", len(rows), "maxw:", maxw, flush=True)

for i, (text, w) in enumerate(rows):
    code = "".join(lazy_pinyin(text, errors="ignore"))
    if not code or not re.fullmatch(r"[a-z]{1,20}", code):
        continue
    put(text, code, int(w / maxw * 1000000))
    if (i + 1) % 30000 == 0:
        print("processed", i + 1, flush=True)

with open(os.path.join(OUT, "pinyin.txt"), "w", encoding="utf-8") as f:
    for (text, code), w in merged.items():
        f.write(f"{text}\t{code}\t{w}\n")
print("merged total:", len(merged), flush=True)
print("size:", os.path.getsize(os.path.join(OUT, "pinyin.txt")), flush=True)