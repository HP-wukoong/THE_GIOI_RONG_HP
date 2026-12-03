#!/usr/bin/env python3
"""Thay logo WapTai.COM (infun.png) trong tài nguyên bằng logo "Hoài Phúc" (cùng kích thước, cùng kiểu chữ vàng viền đỏ).

Dùng: python3 tools/brand.py <thư_mục_assets_game> <file_font_đậm.ttf>
"""
import sys
from PIL import Image, ImageDraw, ImageFilter, ImageFont

TEXT = "Hoài Phúc"


def logo(size, bg, font_path, max_h):
    w, h = size
    fs = max_h
    while fs > 6:
        f = ImageFont.truetype(font_path, fs)
        box = f.getbbox(TEXT, stroke_width=max(1, fs // 9))
        if box[2] - box[0] <= w - 4 and box[3] - box[1] <= h - 4:
            break
        fs -= 1
    sw = max(1, fs // 9)
    box = f.getbbox(TEXT, stroke_width=sw)
    tw, th = box[2] - box[0], box[3] - box[1]
    x = (w - tw) // 2 - box[0]
    y = (h - th) // 2 - box[1]
    glow = Image.new("RGBA", size, (0, 0, 0, 0))
    ImageDraw.Draw(glow).text((x, y), TEXT, font=f, fill=(255, 40, 0, 255), stroke_width=sw + 2, stroke_fill=(255, 40, 0, 255))
    glow = glow.filter(ImageFilter.GaussianBlur(max(1, fs // 10)))
    base = Image.new("RGBA", size, bg)
    base.alpha_composite(glow)
    txt = Image.new("RGBA", size, (0, 0, 0, 0))
    d = ImageDraw.Draw(txt)
    d.text((x, y), TEXT, font=f, fill=(255, 236, 60, 255), stroke_width=sw, stroke_fill=(200, 20, 0, 255))
    # vệt sáng phía trên chữ
    hi = Image.new("RGBA", size, (0, 0, 0, 0))
    ImageDraw.Draw(hi).text((x, y), TEXT, font=f, fill=(255, 255, 200, 255))
    mask = Image.new("L", size, 0)
    ImageDraw.Draw(mask).rectangle([0, 0, w, y + box[1] + th // 2], fill=110)
    txt.paste(hi, (0, 0), Image.composite(hi.getchannel("A"), Image.new("L", size, 0), mask))
    base.alpha_composite(txt)
    if bg[3] == 0:
        # bỏ bán trong suốt rất mờ để J2ME-style sạch hơn
        px = base.load()
        for j in range(h):
            for i in range(w):
                r, g, b, a = px[i, j]
                if a < 40:
                    px[i, j] = (0, 0, 0, 0)
    return base


def main():
    root, font = sys.argv[1], sys.argv[2]
    # Thế Giới Rồng: logo WapTai.COM ở màn mở đầu là infun.png (141x42, nền trong suốt)
    logo((141, 42), (0, 0, 0, 0), font, 30).save(f"{root}/infun.png")
    print("Đã thay logo infun.png")


if __name__ == "__main__":
    main()
