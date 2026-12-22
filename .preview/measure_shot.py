#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""逐像素测量用户截图 IMG_20261222_214832.jpg 的键盘几何参数。"""
from PIL import Image

P = "/home/ldx/桌面/IMG_20261222_214832.jpg"
im = Image.open(P).convert("RGB")
W, H = im.size
px = im.load()
print("size:", W, H)


def cls(x, y):
    r, g, b = px[x, y]
    if r > 243 and g > 243 and b > 243:
        return "W"  # 白键帽 / 候选栏白底
    if b > r + 25 and b > 150 and r < 150:
        return "B"  # 蓝色 Enter
    if abs(r - g) < 14 and abs(g - b) < 22 and 150 < r < 215 and b >= r:
        return "F"  # 灰蓝功能键
    if r > 215 and g > 215 and b > 215:
        return "L"  # 浅灰键盘底 / 候选栏底
    return "?"


def runs_h(y, x0=0, x1=None, kinds=("W",)):
    x1 = W if x1 is None else x1
    out = []
    cur = None
    for x in range(x0, x1):
        k = cls(x, y)
        ok = k in kinds
        if ok and cur is None:
            cur = [x, x]
        elif ok:
            cur[1] = x
        elif cur is not None:
            if cur[1] - cur[0] >= 3:
                out.append(tuple(cur))
            cur = None
    if cur is not None and cur[1] - cur[0] >= 3:
        out.append(tuple(cur))
    return out


def runs_v(x, y0=0, y1=None, kinds=("W",)):
    y1 = H if y1 is None else y1
    out = []
    cur = None
    for y in range(y0, y1):
        k = cls(x, y)
        ok = k in kinds
        if ok and cur is None:
            cur = [y, y]
        elif ok:
            cur[1] = y
        elif cur is not None:
            if cur[1] - cur[0] >= 3:
                out.append(tuple(cur))
            cur = None
    if cur is not None and cur[1] - cur[0] >= 3:
        out.append(tuple(cur))
    return out


# 1) 垂直方向：候选栏 / 键盘底分界
print("\n-- column x=8 classes --")
prev = None
for y in range(0, H, 2):
    k = cls(8, y)
    if k != prev:
        print(y, k, px[8, y])
        prev = k

# 2) 键盘背景起始 y：找第一行白键
col = W // 2
print("\n-- vertical white runs at x=%d --" % col, runs_v(col, kinds=("W",)))
print("-- vertical white runs at x=60 --", runs_v(60, kinds=("W",)))
print("-- vertical F/B runs at x=60 --", runs_v(60, kinds=("F", "B")))
print("-- vertical F/B runs at x=%d --" % (W - 60), runs_v(W - 60, kinds=("F", "B")))
print("-- vertical W runs at x=%d --" % (W - 60), runs_v(W - 60, kinds=("W",)))