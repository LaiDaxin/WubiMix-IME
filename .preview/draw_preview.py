#!/usr/bin/env python3
"""绘制五笔混输 v1.2.5 预览图：几何逐像素复刻用户截图（基准宽 1080）。
候选栏 151；上留白 34；行面 151+底影 4；行距 41/40/40；下留白 18；
侧留白 16；键距 14；二行居中；三行 Shift/退格 133 旁距 27；四行键距 15。
高度调节只缩间距，键帽不变。"""
from PIL import Image, ImageDraw, ImageFont
from functools import lru_cache

S = 2
W = 1080 * S
BAR_H = 151
TOP, FACE, SHADOW, ROWH = 34, 151, 4, 155
VGAPS = [41, 40, 40]
BOTTOM, SIDE, GAP, GAP2, GAP4, SHIFTW, RADIUS = 18, 16, 14, 27, 15, 133, 13
LETTER, SUB, FUNC, PUNCT, SUFFIX = 62, 32, 50, 46, 30

REG = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
BOLD = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"


@lru_cache(maxsize=None)
def font(size, bold=False):
    return ImageFont.truetype(BOLD if bold else REG, max(1, int(round(size * S))), index=2)


def hexc(h):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255)


SK = dict(bg="#E2E3E7", key="#FFFFFF", wall="#7A8189", wallL="#A6ACB6",
          text="#26272B", sub="#A8B0B8", sp="#AAB1C3", spWall="#747D8E", spWallL="#9CA3AD",
          accent="#558EFF", acWall="#3F75CF", acWallL="#4C73AE",
          barBg="#F7F8FA", barText="#2A2B30", barSub="#7C8798", hide="#8594A9",
          selBg="#558EFF", selText="#FFFFFF")

R1 = [("q", "1"), ("w", "2"), ("e", "3"), ("r", "4"), ("t", "5"),
      ("y", "6"), ("u", "7"), ("i", "8"), ("o", "9"), ("p", "0")]
R2 = [("a", "~"), ("s", "@"), ("d", "#"), ("f", "$"), ("g", "%"),
      ("h", "&"), ("j", "*"), ("k", "("), ("l", ")")]
R3 = [("z", "'"), ("x", "/"), ("c", "-"), ("v", "_"), ("b", ":"),
      ("n", ";"), ("m", "、")]
W4 = [145, 110, 92, 266, 92, 110, 143]


def distribute(total, n):
    base, rem = divmod(total, n)
    out = [base] * n
    for i in range(rem):
        out[i // 2 if i % 2 == 0 else n - 1 - i // 2] += 1
    return out


AVAIL1 = 1080 - 2 * SIDE - 9 * GAP
W1 = distribute(AVAIL1, 10)
W2 = [AVAIL1 // 10] * 9
LEFT2 = (1080 - (sum(W2) + 8 * GAP)) // 2
W3 = distribute(1080 - 2 * SIDE - 2 * SHIFTW - 2 * GAP2 - 6 * GAP, 7)


def text_c(d, cx, cy, s, f, fill):
    b = d.textbbox((0, 0), s, font=f)
    d.text((cx - (b[2] - b[0]) / 2 - b[0], cy - (b[3] - b[1]) / 2 - b[1]), s, font=f, fill=fill)


def key(d, x, y, w, label, hint=None, special=False, icon=None, sub=None, suffix=None, tsp=None, kh=ROWH, upper=True):
    x, y, w = x * S, y * S, w * S
    h = kh * S
    r = RADIUS * S
    if icon == "enter":
        ft, wt, wl, tc = hexc(SK["accent"]), hexc(SK["acWall"]), hexc(SK["acWallL"]), (255, 255, 255, 255)
    elif special:
        ft, wt, wl, tc = hexc(SK["sp"]), hexc(SK["spWall"]), hexc(SK["spWallL"]), (255, 255, 255, 255)
    else:
        ft, wt, wl, tc = hexc(SK["key"]), hexc(SK["wall"]), hexc(SK["wallL"]), hexc(SK["text"])
    d.rounded_rectangle((x, y + SHADOW * S, x + w - 1, y + h - 1), radius=r, fill=wl)
    d.rounded_rectangle((x, y + SHADOW * S, x + w - 1, y + h - 1 - S), radius=r, fill=wt)
    d.rounded_rectangle((x, y, x + w - 1, y + (kh - SHADOW) * S - 1), radius=r, fill=ft)
    cx = x + w / 2
    fh = (kh - SHADOW) * S
    cy = y + fh / 2
    if icon == "shift":
        ah, aw = 41 * S, 52 * S
        stem = aw * 0.42
        hb = cy - ah * 0.08
        d.polygon([(cx, cy - ah / 2), (cx + aw / 2, hb), (cx + stem / 2, hb),
                   (cx + stem / 2, cy + ah / 2), (cx - stem / 2, cy + ah / 2),
                   (cx - stem / 2, hb), (cx - aw / 2, hb)], fill=tc)
        return
    if icon == "backspace":
        s = 28.75 * S
        d.polygon([(cx + s * 1.15, cy - s * 0.8), (cx - s * 0.35, cy - s * 0.8),
                   (cx - s * 1.15, cy), (cx - s * 0.35, cy + s * 0.8),
                   (cx + s * 1.15, cy + s * 0.8)], fill=tc)
        k, xx = s * 0.32, cx + s * 0.4
        d.line((xx - k, cy - k, xx + k, cy + k), fill=hexc(SK["sp"]), width=5 * S)
        d.line((xx - k, cy + k, xx + k, cy - k), fill=hexc(SK["sp"]), width=5 * S)
        return
    if icon == "enter":
        ew, eh = 62 * S, 42 * S
        d.line([(cx + ew * 0.48, cy - eh * 0.43), (cx + ew * 0.48, cy + eh * 0.12),
                (cx - ew * 0.06, cy + eh * 0.12)], fill=tc, width=10 * S, joint="curve")
        d.polygon([(cx - ew * 0.5, cy + eh * 0.12), (cx - ew * 0.06, cy - eh * 0.29),
                   (cx - ew * 0.06, cy + eh * 0.52)], fill=tc)
        return
    if icon == "space":
        hw, yb, tick = 46 * S, y + fh * 0.728, 14 * S
        d.line((cx - hw, yb, cx + hw, yb), fill=hexc(SK["text"]), width=5 * S)
        d.line((cx - hw, yb, cx - hw, yb - tick), fill=hexc(SK["text"]), width=5 * S)
        d.line((cx + hw, yb, cx + hw, yb - tick), fill=hexc(SK["text"]), width=5 * S)
        return
    if sub:
        text_c(d, cx, y + fh * 0.26, sub, font(SUB), hexc(SK["sub"]))
        text_c(d, cx, y + fh * 0.64, label, font(PUNCT), tc)
        return
    if suffix:
        text_c(d, x + w * 0.30, cy, label, font(FUNC), tc)
        text_c(d, x + w * 0.70, cy, suffix, font(SUFFIX), (255, 255, 255, 153))
        return
    size = tsp or (FUNC if special else LETTER)
    ly = y + fh * 0.60 if hint else cy
    lab = label.upper() if (upper and label.isascii() and label.isalpha()) else label
    text_c(d, cx, ly, lab, font(size), tc)
    if hint:
        text_c(d, cx, y + fh * 0.20, hint, font(SUB), hexc(SK["sub"]))


def kb_h(s):
    return TOP * s + 4 * ROWH + sum(VGAPS) * s + BOTTOM * s


def draw_keyboard(d, y, s, zh=True):
    h = kb_h(s)
    d.rectangle((0, y * S, W - 1, (y + h) * S - 1), fill=hexc(SK["bg"]))
    ry = y + TOP * s
    x = SIDE
    for i, (l, hint) in enumerate(R1):
        key(d, x, ry, W1[i], l, hint=hint, upper=zh)
        x += W1[i] + GAP
    ry += ROWH + VGAPS[0] * s
    x = LEFT2
    for i, (l, hint) in enumerate(R2):
        key(d, x, ry, W2[i], l, hint=hint, upper=zh)
        x += W2[i] + GAP
    ry += ROWH + VGAPS[1] * s
    key(d, SIDE, ry, SHIFTW, "", special=True, icon="shift")
    x = SIDE + SHIFTW + GAP2
    for i, (l, hint) in enumerate(R3):
        key(d, x, ry, W3[i], l, hint=hint, upper=zh)
        x += W3[i] + GAP
    key(d, x + GAP2 - GAP, ry, SHIFTW, "", special=True, icon="backspace")
    ry += ROWH + VGAPS[2] * s
    x = SIDE
    items = [("123", None, True, None, {}),
             ("中" if zh else "英", None, True, None, {"suffix": "/英" if zh else "/中"}),
             (",", None, False, None, {"sub": "!"}), ("", None, False, "space", {}),
             ("。", None, False, None, {"sub": "?"}), ("符", None, True, None, {}),
             ("", None, True, "enter", {})]
    for i, (l, hint, sp, ic, ex) in enumerate(items):
        key(d, x, ry, W4[i], l, hint=hint, special=sp, icon=ic, **ex)
        x += W4[i] + GAP4
    return h


CANDS = [("你好", "wqvb"), ("拟好", None), ("泥好", None), ("尼好", None)]
ASSOC = [("我们", None), ("我的", None), ("我是", None), ("我国", None)]
CALC_CANDS = [("1+1", None), ("1+1=2", None)]


def draw_bar(d, y, idle=False, code=None, cands=None):
    d.rectangle((0, y * S, W - 1, (y + BAR_H) * S - 1), fill=hexc(SK["barBg"]))
    cy = (y + BAR_H / 2) * S
    iw, ih = 66 * S, 52 * S
    hx = W - 56 * S - iw
    kx = hx - 47 * S - iw
    # 键盘轮廓图标（与收起同盒同尺寸）
    st = 5 * S
    d.rounded_rectangle((kx + st / 2, cy - ih / 2 + st / 2, kx + iw - st / 2, cy + ih / 2 - st / 2),
                        radius=8 * S, outline=hexc(SK["barSub"]), width=st)
    dr = 3 * S
    for i in range(4):
        px_ = kx + iw * 0.24 + i * iw * 0.173
        d.ellipse((px_ - dr, cy - ih * 0.18 - dr, px_ + dr, cy - ih * 0.18 + dr), fill=hexc(SK["barSub"]))
    for i in range(3):
        px_ = kx + iw * 0.32 + i * iw * 0.18
        d.ellipse((px_ - dr, cy + ih * 0.02 - dr, px_ + dr, cy + ih * 0.02 + dr), fill=hexc(SK["barSub"]))
    d.line((kx + iw * 0.24, cy + ih * 0.24, kx + iw * 0.76, cy + ih * 0.24), fill=hexc(SK["barSub"]), width=st)
    # 收起按钮
    d.rounded_rectangle((hx, cy - ih / 2, hx + iw, cy + ih / 2), radius=10 * S, fill=hexc(SK["hide"]))
    d.line([(hx + iw / 2 - iw * 0.26, cy - ih * 0.10), (hx + iw / 2, cy + ih * 0.16),
            (hx + iw / 2 + iw * 0.26, cy - ih * 0.10)], fill=(255, 255, 255, 255), width=8 * S, joint="curve")
    if idle:
        return
    if code:
        text_c(d, 40 * S, cy, code, font(38, True), hexc(SK["accent"]))
        cx = 130 * S
    else:
        cx = 40 * S
    for i, (t, hint) in enumerate(cands or CANDS):
        f = font(48, True) if i == 0 else font(48)
        b = d.textbbox((0, 0), t, font=f)
        tw = b[2] - b[0]
        hw = 0
        if hint:
            hb = d.textbbox((0, 0), hint, font=font(29))
            hw = hb[2] - hb[0] + 8 * S
        pad = 24 * S
        text_c(d, cx + pad + tw / 2, cy, t, f, hexc(SK["barText"]))
        if hint:
            text_c(d, cx + pad + tw + 8 * S + hw / 2 - 4 * S, cy, hint, font(29), hexc(SK["barSub"]))
        cx += tw + hw + 2 * pad


COMMON_SYMS = ["，", "。", "、", "？", "！", "；", "：", "‘",
               "’", "“", "”", "（", "）", "【", "】", "《",
               "》", "～", "·", "…", "＠", "＃", "￥", "％",
               "＆", "＊", "＋", "－", "＝", "／", "＼", "｜"]
TAB_NAMES = ["常用", "数学", "特殊", "序号", "单位", "emoji"]
EMOJI_SYMS = ["\U0001F600", "\U0001F601", "\U0001F602", "\U0001F923", "\U0001F60A", "\U0001F60D", "\U0001F618", "\U0001F61C",
              "\U0001F914", "\U0001F60E", "\U0001F622", "\U0001F62D", "\U0001F621", "\U0001F970", "\U0001F634", "\U0001F917",
              "\U0001F44D", "\U0001F44E", "\U0001F44C", "\u270C\uFE0F", "\U0001F64F", "\U0001F4AA", "\u2764\uFE0F", "\U0001F494",
              "\u2B50", "\U0001F389", "\U0001F381", "\U0001F339", "\U0001F340", "\u2600\uFE0F", "\U0001F525", "\U0001F4AF"]
P_ROWH, P_BOTTOMH = 116, 155
CUR_IMG = None


@lru_cache(maxsize=None)
def efont():
    return ImageFont.truetype("/usr/share/fonts/truetype/noto/NotoColorEmoji.ttf", 109)


def draw_emoji(cx, cy, ch, size):
    tmp = Image.new("RGBA", (220, 220), (0, 0, 0, 0))
    td = ImageDraw.Draw(tmp)
    td.text((30, 30), ch, font=efont(), embedded_color=True)
    bb = tmp.getbbox()
    if not bb:
        return
    tmp = tmp.crop(bb).resize((size, size), Image.LANCZOS)
    CUR_IMG.paste(tmp, (int(cx - size / 2), int(cy - size / 2)), tmp)


def panel_h(s):
    # 与键盘总高同公式：固定键帽 619 + 间距 173×s
    return 4 * P_ROWH + P_BOTTOMH + (34 + 3 * 27 + 40 + 18) * s


def draw_panel(d, y, s, active=5):
    h = panel_h(s)
    d.rectangle((0, y * S, W - 1, (y + h) * S - 1), fill=hexc(SK["bg"]))
    ry = y + 34 * s
    tab_w = 120
    body_h = 4 * P_ROWH + 3 * 27 * s
    th = (body_h - 6 * 8) / 6
    ty = ry + 4
    for i, name in enumerate(TAB_NAMES):
        if i == active:
            d.rounded_rectangle((16 * S, ty * S, (16 + tab_w) * S, (ty + th) * S),
                                radius=8 * S, fill=hexc(SK["selBg"]))
            text_c(d, (16 + tab_w / 2) * S, (ty + th / 2) * S, name, font(34, True), hexc(SK["selText"]))
        else:
            text_c(d, (16 + tab_w / 2) * S, (ty + th / 2) * S, name, font(34), hexc(SK["barSub"]))
        ty += th + 8
    gx = 16 + tab_w + 14
    gw = 1080 - 2 * 16 - tab_w - 14
    is_emoji = active == len(TAB_NAMES) - 1
    syms = EMOJI_SYMS if is_emoji else COMMON_SYMS
    cols = (len(syms) + 3) // 4
    kw = (gw - (cols - 1) * 14) / cols
    gry = ry
    for r in range(4):
        cx = gx
        for c in range(cols):
            idx = r * cols + c
            if idx < len(syms):
                if is_emoji:
                    key(d, cx, gry, kw, "", tsp=44, kh=P_ROWH)
                    draw_emoji((cx + kw / 2) * S, (gry + (P_ROWH - SHADOW) / 2) * S, syms[idx], 44 * S)
                else:
                    key(d, cx, gry, kw, syms[idx], tsp=44, kh=P_ROWH)
            cx += kw + 14
        gry += P_ROWH + 27 * s
    by = ry + body_h + 40 * s
    cx = 16
    availB = 1080 - 2 * 16 - 2 * 15
    for label, wt, ic in [("返回键盘", 2, None), ("空格", 4, None), ("", 2, "backspace")]:
        kw = availB * wt / 8
        key(d, cx, by, kw, label, special=True, icon=ic, kh=P_BOTTOMH)
        cx += kw + 15
    return h


def draw_numbers(d, y, s):
    h = panel_h(s)
    d.rectangle((0, y * S, W - 1, (y + h) * S - 1), fill=hexc(SK["bg"]))
    ry = y + 34 * s
    gw = 1080 - 2 * 16
    ops = {"+", "-", "×", "÷"}
    w4 = distribute(gw - 3 * 14, 4)
    rows = [["7", "8", "9", "÷"], ["4", "5", "6", "×"], ["1", "2", "3", "-"]]
    gry = ry
    for r in range(3):
        cx = 16
        for i in range(4):
            lab = rows[r][i]
            isop = lab in ops
            key(d, cx, gry, w4[i], lab, tsp=50 if isop else 56, special=isop, kh=P_ROWH)
            cx += w4[i] + 14
        gry += P_ROWH + 27 * s
    avail = gw - 2 * 14
    w0 = avail * 2 // 4
    wdot = avail // 4
    wplus = avail - w0 - wdot
    key(d, 16, gry, w0, "0", tsp=56, kh=P_ROWH)
    key(d, 16 + w0 + 14, gry, wdot, "．", tsp=56, kh=P_ROWH)
    key(d, 16 + w0 + 14 + wdot + 14, gry, wplus, "+", tsp=50, special=True, kh=P_ROWH)
    by = ry + (4 * P_ROWH + 3 * 27 * s) + 40 * s
    cx = 16
    availB = 1080 - 2 * 16 - 2 * 15
    for label, wt, ic in [("返回键盘", 2, None), ("空格", 4, None), ("", 2, "backspace")]:
        kw = availB * wt / 8
        key(d, cx, by, kw, label, special=True, icon=ic, kh=P_BOTTOMH)
        cx += kw + 15
    return h


SEC_HEAD, SEC_GAP, TITLE_H, FOOT_H = 52, 40, 110, 70
SECTIONS = [
    (1.0, "cand", "中文候选 · 首选黑字微加粗 · 无蓝块"),
    (1.0, "en", "英文模式 · 字母小写 · Shift 转大写"),
    (1.0, "assoc", "中文联想 · 上屏后连续联想 · 退格1次退出"),
    (1.0, "calc", "数字面板算式 · 候选 1+1 与 1+1=2"),
    (1.5, "idle", "150% 示例 · 只放大键间距与上下留白"),
    (1.0, "panel", "符号面板 · emoji 页 · 标签不裁切"),
]


def sec_h(mode, s):
    body = panel_h(s) if mode in ("panel", "calc") else kb_h(s)
    bar = 0 if mode == "panel" else BAR_H
    return SEC_HEAD + bar + body + SEC_GAP


H = int(TITLE_H + sum(sec_h(m, s) for s, m, _ in SECTIONS) + FOOT_H)
img = Image.new("RGB", (W, H * S), hexc("#F7F8FA")[:3])
CUR_IMG = img
d = ImageDraw.Draw(img)
text_c(d, W / 2, 44 * S, "五笔混输 v1.2.5 · 算式候选 / 中文联想 / 黑字候选", font(40, True), hexc("#172554"))
text_c(d, W / 2, 86 * S, "数字面板 1+1 与 1+1=2 · 上屏后连续联想退格退出 · 候选黑字微加粗", font(22), hexc("#64748B"))
y = TITLE_H
for s, mode, note in SECTIONS:
    title = {"panel": "默认 · 符号面板（emoji 页）", "calc": "默认 · 123 数字面板（算式候选）",
             "assoc": "中文 · 联想候选", "en": "英文 · 小写（Shift 后大写）"}.get(mode, "默认 · %d%%" % round(s * 100))
    d.text((16 * S, (y + 6) * S), title, font=font(29, True), fill=hexc("#1E3A8A"))
    b = d.textbbox((0, 0), note, font=font(22))
    d.text((W - 16 * S - (b[2] - b[0]), (y + 22) * S), note, font=font(22), fill=hexc("#94A3B8"))
    y += SEC_HEAD
    if mode != "panel":
        if mode == "cand":
            draw_bar(d, y, code="nihao", cands=CANDS)
        elif mode == "calc":
            draw_bar(d, y, cands=CALC_CANDS)
        elif mode == "assoc":
            draw_bar(d, y, cands=ASSOC)
        else:
            draw_bar(d, y, idle=True)
        y += BAR_H
    if mode == "panel":
        y += draw_panel(d, y, s) + SEC_GAP
    elif mode == "calc":
        y += draw_numbers(d, y, s) + SEC_GAP
    else:
        y += draw_keyboard(d, y, s, zh=(mode != "en")) + SEC_GAP
text_c(d, W / 2, (H - 36) * S, "候选黑字微加粗 · 上屏后联想/退格退出 · 123→算式候选(原式与=结果) · 符→emoji页",
       font(21), hexc("#64748B"))
img = img.resize((W // S, H), Image.LANCZOS)
out = "/home/ldx/文档/输入法/键盘布局预览-v1.2.5.png"
img.save(out)
print("SAVED", out, img.size)
