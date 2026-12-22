#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""测量截图：每行键位 x 范围、间距、圆角、字形高度、图标 bbox、阴影厚度。"""
from PIL import Image

P = "/home/ldx/桌面/IMG_20261222_214832.jpg"
im = Image.open(P).convert("RGB")
W, H = im.size
px = im.load()


def cls(x, y):
    r, g, b = px[x, y]
    if r > 243 and g > 243 and b > 243:
        return "W"
    if b > r + 25 and b > 150 and r < 150:
        return "B"
    if abs(r - g) < 14 and abs(g - b) < 22 and 150 < r < 215 and b >= r:
        return "F"
    if r > 215 and g > 215 and b > 215:
        return "L"
    return "?"


def runs_h(y, kinds, x0=0, x1=W, minlen=3):
    out, cur = [], None
    for x in range(x0, x1):
        ok = cls(x, y) in kinds
        if ok and cur is None:
            cur = [x, x]
        elif ok:
            cur[1] = x
        elif cur is not None:
            if cur[1] - cur[0] >= minlen:
                out.append(tuple(cur))
            cur = None
    if cur is not None and cur[1] - cur[0] >= minlen:
        out.append(tuple(cur))
    return out


rows = {1: 185, 2: 381, 3: 576, 4: 771}
for r, y0 in rows.items():
    y = y0 + 8
    ks = runs_h(y, ("W", "F", "B"))
    print("row%d y=%d keys=%s" % (r, y, ks))
    gaps = [ks[i + 1][0] - ks[i][1] - 1 for i in range(len(ks) - 1)]
    widths = [b - a + 1 for a, b in ks]
    print("   widths=%s gaps=%s" % (widths, gaps))

print("\n-- shadow / gap column x=60, y 330..385 --")
for y in range(330, 386):
    print(y, px[60, y], cls(60, y))
print("\n-- bottom column x=540, y 915..943 --")
for y in range(915, H):
    print(y, px[540, y], cls(540, y))
print("\n-- top column x=60, y 150..190 --")
for y in range(150, 191):
    print(y, px[60, y], cls(60, y))


def bbox(x0, x1, y0, y1, pred):
    xs, ys = [], []
    for y in range(y0, y1):
        for x in range(x0, x1):
            if pred(px[x, y]):
                xs.append(x)
                ys.append(y)
    if not xs:
        return None
    return (min(xs), max(xs), min(ys), max(ys))


dark = lambda c: c[0] < 120 and c[1] < 120 and c[2] < 130
gray = lambda c: 140 < c[0] < 215 and c[2] >= c[0] and abs(c[0] - c[1]) < 16
white = lambda c: c[0] > 243 and c[1] > 243 and c[2] > 243

print("\nQ letter bbox:", bbox(20, 105, 220, 336, dark))
print("digit1 bbox:", bbox(20, 105, 186, 220, gray))
print("A letter bbox:", bbox(75, 160, 415, 532, dark))
print("sub ~ bbox:", bbox(75, 160, 382, 415, gray))
print("shift arrow bbox:", bbox(16, 148, 576, 727, white))
print("backspace bbox:", bbox(935, 1064, 576, 727, white))
print("enter arrow bbox:", bbox(925, 1064, 771, 922, white))
print("space bracket bbox:", bbox(410, 670, 771, 922, dark))
print("123 text bbox:", bbox(16, 160, 771, 922, white))
print("zhong text bbox:", bbox(175, 285, 771, 922, white))

# 候选栏右侧图标 bbox（y<152）
print("\ncand icons region:")
ks = runs_h(76, ("F", "B", "?"), x0=700, minlen=2)
print("  h-runs y=76:", ks)
print("  keyboard icon bbox:", bbox(820, 940, 20, 140, lambda c: not white(c) and not (c[0] > 240 and c[1] > 240)))
print("  hide icon bbox:", bbox(950, 1060, 20, 140, lambda c: not white(c) and not (c[0] > 240 and c[1] > 240)))

# 圆角：row1 key0 左边缘随 y 变化
print("\ncorner probe row1 key0:")
for y in range(185, 205):
    rr = runs_h(y, ("W",), x0=0, x1=120, minlen=1)
    print(y, rr[0] if rr else None)