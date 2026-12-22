#!/usr/bin/env python3
# 将 rime 开源词典(YAML+TSV)转换为输入法引擎使用的紧凑 TSV: text\tcode\tweight
import re, os, sys

SRC = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(SRC, "..", "app", "src", "main", "assets", "dict")
os.makedirs(OUT, exist_ok=True)

def data_lines(path):
    started = False
    with open(path, encoding="utf-8") as f:
        for line in f:
            line = line.rstrip("\n")
            if not started:
                if line.strip() == "...":
                    started = True
                continue
            if not line or line.startswith("#"):
                continue
            yield line

def conv_wubi():
    n = 0
    seen = set()
    with open(os.path.join(OUT, "wubi86.txt"), "w", encoding="utf-8") as out:
        for line in data_lines(os.path.join(SRC, "wubi86.dict.yaml")):
            parts = line.split("\t")
            if len(parts) < 2:
                continue
            text, code = parts[0].strip(), parts[1].strip().lower()
            if not text or not re.fullmatch(r"[a-z]{1,4}", code):
                continue
            w = 0
            if len(parts) >= 3:
                try:
                    w = int(float(parts[2].rstrip("%")))
                except ValueError:
                    w = 0
            key = (text, code)
            if key in seen:
                continue
            seen.add(key)
            out.write(f"{text}\t{code}\t{w}\n")
            n += 1
    print("wubi86 entries:", n)

def conv_pinyin():
    n = 0
    seen = set()
    with open(os.path.join(OUT, "pinyin.txt"), "w", encoding="utf-8") as out:
        for line in data_lines(os.path.join(SRC, "luna_pinyin.dict.yaml")):
            parts = line.split("\t")
            if len(parts) < 2:
                continue
            text = parts[0].strip()
            code = re.sub(r"[^a-z]", "", parts[1].strip().lower())
            if not text or not code or len(code) > 20:
                continue
            w = 0.0
            if len(parts) >= 3:
                try:
                    w = float(parts[2].rstrip("%"))
                except ValueError:
                    w = 0.0
            key = (text, code)
            if key in seen:
                continue
            seen.add(key)
            out.write(f"{text}\t{code}\t{int(w * 10000)}\n")
            n += 1
    print("pinyin entries:", n)

conv_wubi()
conv_pinyin()
for f in ("wubi86.txt", "pinyin.txt"):
    p = os.path.join(OUT, f)
    print(f, os.path.getsize(p), "bytes")