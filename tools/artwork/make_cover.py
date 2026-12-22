#!/usr/bin/env python3
"""Engrave an Arabic title into a blank book cover generated from Meta AI.

Usage:  python3 make_cover.py SRC.jpg "صحيح البخاري" OUT.jpg [--size 148] [--y 0.47]

The relief is: gold foil gradient (bright top -> deeper bottom) with a fine grain,
a dark inner edge at the TOP of each glyph (light comes from above, so an engraved
letter is shadowed on its upper wall), a light rim on the lower lip, and a soft
outer drop shadow so it sits in the leather.
"""
import sys, argparse
from PIL import Image, ImageDraw, ImageFont, ImageFilter
import numpy as np

FONT = '/usr/share/fonts/truetype/noto/NotoNaskhArabic-Bold.ttf'

ap = argparse.ArgumentParser()
ap.add_argument('src'); ap.add_argument('title'); ap.add_argument('out')
ap.add_argument('--size', type=int, default=148)
ap.add_argument('--y', type=float, default=0.47)
ap.add_argument('--quality', type=int, default=94)
a = ap.parse_args()

im = Image.open(a.src).convert('RGB')
W, H = im.size

f = ImageFont.truetype(FONT, a.size)
d0 = ImageDraw.Draw(Image.new('L', (1, 1)))
b = d0.textbbox((0, 0), a.title, font=f, direction='rtl', language='ar')
tw, th = b[2] - b[0], b[3] - b[1]
m = Image.new('L', (W, H), 0)
dm = ImageDraw.Draw(m)
dm.text(((W - tw) // 2 - b[0], int(H * a.y) - th // 2 - b[1]),
        a.title, font=f, fill=255, direction='rtl', language='ar')
M = np.asarray(m).astype(np.float32) / 255.0

def blur(arr, r):
    return np.asarray(Image.fromarray((np.clip(arr, 0, 1) * 255).astype('uint8'))
                      .filter(ImageFilter.GaussianBlur(r))).astype(np.float32) / 255.0

inner = np.zeros_like(M); inner[3:, :] = M[:-3, :]
inner = blur(inner, 5) * M

outer = np.zeros_like(M); outer[5:, 3:] = M[:-5, :-3]
outer = blur(outer, 9) * (1.0 - M)

rim = np.zeros_like(M); rim[:-2, :] = M[2:, :]
rim = blur(rim, 2) * (1.0 - M)

base = np.asarray(im).astype(np.float32)
yy = np.arange(H)[:, None].astype(np.float32)
xx = np.arange(W)[None, :].astype(np.float32)
ty = yy / H
sheen = 0.10 * np.cos((xx / W - 0.35) * 3.0)
top = np.array([236, 205, 158], np.float32)
bot = np.array([176, 141, 96], np.float32)
grad = top[None, None, :] * (1 - ty[..., None]) + bot[None, None, :] * ty[..., None]
grad = grad + sheen[..., None] * 255.0 * 0.35
grad = np.clip(grad, 0, 255)
grain = np.random.default_rng(7).normal(0, 4.0, (H, W, 1)).astype(np.float32)
grad = np.clip(grad + grain, 0, 255)

out = base * (1 - 0.55 * outer[..., None])
fill = grad * (1.0 - 0.45 * inner[..., None])
out = out * (1 - M[..., None]) + fill * M[..., None]
out = out + rim[..., None] * np.array([255, 240, 210], np.float32) * 0.35
Image.fromarray(np.clip(out, 0, 255).astype('uint8')).save(a.out, quality=a.quality)
print(f'{a.out}  {W}x{H}  "{a.title}"  tw={tw} th={th}')
