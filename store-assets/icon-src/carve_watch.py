"""Carve 馬 into Gemini's blank watch-icon pieces (w1-w5) in the board's Kai, as an engraving, and
lay them out as round watch icons beside the other watch apps' icons."""
import glob
import os

import numpy as np
from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

D = '/Users/ying/claude/.work/watch-icon-1206'
KAI = '/Users/ying/claude/chinese_chess_mobile/app/src/main/res/font/jade_chess_kai.ttf'
LABEL = '/System/Library/Fonts/Hiragino Sans GB.ttc'
GLYPH = '馬'


def piece_circle(img):
    """Centre and radius of the light piece on the blue ground."""
    a = np.asarray(img.convert('RGB')).astype(int)
    r, g, b = a[..., 0], a[..., 1], a[..., 2]
    m = ((r + g + b) / 3 > 190) & (r > b - 40)   # light and not saturated blue
    ys, xs = np.nonzero(m)
    x0, x1 = np.percentile(xs, [0.5, 99.5])
    y0, y1 = np.percentile(ys, [0.5, 99.5])
    return (x0 + x1) / 2, (y0 + y1) / 2, ((x1 - x0) + (y1 - y0)) / 4


def carve(path):
    img = Image.open(path).convert('RGBA')
    s = img.width
    cx, cy, R = piece_circle(img)
    font = ImageFont.truetype(KAI, int(R * 1.2))
    probe = Image.new('L', (s, s), 0)
    ImageDraw.Draw(probe).text((s // 2, s // 2), GLYPH, font=font, fill=255,
                               stroke_width=max(2, s // 170), stroke_fill=255)
    g = probe.crop(probe.getbbox())
    mask = Image.new('L', (s, s), 0)
    mask.paste(g, (int(cx - g.width / 2), int(cy - g.height / 2)))
    fill, dark, light = (43, 66, 181), (20, 30, 98), (250, 250, 255)
    off = max(2, s // 300)
    shadow = ImageChops.subtract(mask, ImageChops.offset(mask, off, off)).filter(ImageFilter.GaussianBlur(off * 0.8))
    high = ImageChops.subtract(ImageChops.offset(mask, off, off), mask).filter(ImageFilter.GaussianBlur(off * 0.8))
    out = img.copy()
    out.paste(Image.new('RGBA', (s, s), fill + (255,)), (0, 0), mask)
    out.paste(Image.new('RGBA', (s, s), dark + (255,)), (0, 0), shadow.point(lambda v: int(v * 0.8)))
    out.paste(Image.new('RGBA', (s, s), light + (255,)), (0, 0), high.point(lambda v: int(v * 0.55)))
    return out


def round_icon(img, size):
    im = img.convert('RGBA').resize((size, size), Image.LANCZOS)
    m = Image.new('L', (size * 4, size * 4), 0)
    ImageDraw.Draw(m).ellipse([0, 0, size * 4 - 1, size * 4 - 1], fill=255)
    im.putalpha(m.resize((size, size), Image.LANCZOS))
    return im


def main():
    os.makedirs(f'{D}/carved', exist_ok=True)
    done = []
    for p in sorted(glob.glob(f'{D}/w[0-9].png')):
        out = carve(p)
        q = f'{D}/carved/{os.path.basename(p)}'
        out.save(q)
        done.append(q)
    W, H = 1500, 760
    S = Image.new('RGB', (W, H), (20, 20, 24))
    d = ImageDraw.Draw(S)
    fT = ImageFont.truetype(LABEL, 30)
    fS = ImageFont.truetype(LABEL, 22)
    d.text((40, 26), '手表象棋新图标：Gemini 画棋子，「馬」用棋盘楷体刻上', font=fT, fill=(235, 235, 240))
    for i, q in enumerate(done):
        big = round_icon(Image.open(q), 230)
        x = 40 + i * 290
        S.paste(big, (x, 90), big)
        lab = os.path.basename(q)[:2]
        d.text((x + 115 - d.textlength(lab, font=fS) / 2, 332), lab, font=fS, fill=(200, 200, 210))
    d.text((40, 400), '手表上的大小，和另外两款手表 App、手机象棋摆在一起：', font=fS, fill=(200, 200, 210))
    row = [('/Users/ying/claude/telewise/store-assets/app-icon-512.png', 'Telewise'),
           ('/Users/ying/claude/WatchReader/store-assets/app-icon-512-s1.png', 'WatchReader'),
           ('/Users/ying/claude/WatchChess/.claude/worktrees/review-1206/store-assets/icon-512.png', '现在'),
           ('/Users/ying/claude/.work/chess-promo-1206/gemini-icon/carved/icon-a1.png', '手机')] + \
          [(q, os.path.basename(q)[:2]) for q in done]
    for j, (p, lab) in enumerate(row):
        if not os.path.exists(p):
            continue
        im = round_icon(Image.open(p), 110)
        x = 40 + j * 160
        S.paste(im, (x, 460), im)
        d.text((x + 55 - d.textlength(lab, font=fS) / 2, 585), lab, font=fS, fill=(200, 200, 210))
    S.save(f'{D}/watch-icon-sheet.jpg', quality=90)
    print('ok', len(done))


if __name__ == '__main__':
    main()
