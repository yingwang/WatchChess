"""Launcher icons for WatchChess from the chosen artwork (Gemini piece w1, 馬 carved).

Adaptive icon: the whole artwork is the background layer, scaled so it fills a little more than the
72dp visible area of the 108dp canvas (the piece then sits well inside the round mask a watch
applies); the margin outside is the artwork stretched and blurred, so a launcher that shows more of
the canvas still sees an even indigo ground. The foreground is transparent. The legacy
ic_launcher.png (pre-26 and some watch launchers) is the artwork cut to a circle.
"""
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter

ART = '/Users/ying/claude/.work/watch-icon-1206/carved/w1.png'
RES = Path(sys.argv[1])
DENS = [('mdpi', 1), ('hdpi', 1.5), ('xhdpi', 2), ('xxhdpi', 3), ('xxxhdpi', 4)]


def circle(img):
    s = img.width
    m = Image.new('L', (s * 4, s * 4), 0)
    ImageDraw.Draw(m).ellipse([0, 0, s * 4 - 1, s * 4 - 1], fill=255)
    out = img.convert('RGBA')
    out.putalpha(m.resize((s, s), Image.LANCZOS))
    return out


def main():
    art = Image.open(ART).convert('RGB')
    for name, f in DENS:
        full = int(round(108 * f))
        inner = int(round(74 * f))
        bg = art.resize((full, full), Image.LANCZOS).filter(ImageFilter.GaussianBlur(full * 0.04))
        bg.paste(art.resize((inner, inner), Image.LANCZOS), ((full - inner) // 2, (full - inner) // 2))
        d = RES / f'mipmap-{name}'
        d.mkdir(parents=True, exist_ok=True)
        bg.save(d / 'ic_launcher_background.png')
        Image.new('RGBA', (full, full), (0, 0, 0, 0)).save(d / 'ic_launcher_foreground.png')
        legacy = int(round(48 * f))
        circle(art.resize((legacy, legacy), Image.LANCZOS)).save(d / 'ic_launcher.png')
    print('ok')


if __name__ == '__main__':
    main()
