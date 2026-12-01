#!/usr/bin/env python3
"""Compose paired, normal-speed previews from the committed animation tracks."""
import argparse
from pathlib import Path
import runpy
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
HELPERS = runpy.run_path(str(ROOT/"scripts/visual-release-sheet.py"))
NAMES = dict(earthquake_mage="지진술사", bomb_impact="폭탄 충돌", steel_heart="강철심장",
             infinite_barrage="무한 포격", life_echo="생명의 잔향", sword_wind="검풍")

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("renders", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    args.output.mkdir(parents=True, exist_ok=True)
    page, draw = HELPERS["page"]("PART 4 → PART 5 · 모션 비교", "Blender 오프라인 · 실제 배포 모델과 서버 키프레임", 905, 1080)
    for index, (key, title) in enumerate(NAMES.items()):
        first = sorted(args.renders.glob(f"before-{key}-*.png"))
        second = sorted(args.renders.glob(f"after-{key}-*.png"))
        assert first and len(first) == len(second) and all(a.stem[7:] == b.stem[6:] for a,b in zip(first,second))
        frames = []
        for tick, (old, new) in enumerate(zip(first,second)):
            gif, caption = HELPERS["page"](title, f"Blender 오프라인 · {tick/10:.1f}초", 510, 278)
            for col, (path, label) in enumerate(((old,"PART 4"),(new,"PART 5"))):
                with Image.open(path) as raw:
                    HELPERS["tile"](gif,caption,raw.convert("RGBA"),15+col*246,92,236,172,label)
            frames.append(gif)
        frames[0].save(args.output/(key+".gif"),save_all=True,append_images=frames[1:],duration=100,loop=0)
        y=105+index*156
        draw.text((20,y+57),title,font=HELPERS["font"](17),fill="#dfe9ef")
        for col, (path,label) in enumerate(zip(
                 (first[2],second[2],first[len(first)//2],second[len(second)//2]),
                 ("PART 4 · 4틱","PART 5 · 4틱","PART 4 · 유지","PART 5 · 유지"))):
            with Image.open(path) as image:
                HELPERS["tile"](page,draw,image.convert("RGBA"),170+180*col,y,170,151,label)
    page.save(args.output/"motion-comparison.png",optimize=True)

if __name__ == "__main__":
    main()
