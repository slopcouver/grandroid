#!/usr/bin/env python3
"""Will a picture still read on a lit wall? test/lamplight.py [--black .1] <in.png> <out.png> [more pairs]   Fails (exit 1) if one won't.
The lit wall adds its own light to every dot, as light (linear), not as screen numbers. And a projector whose black level is set too high
lifts every dark colour first. That was the real trouble on 27 Dec 2026: both came from the maker at 95 of 100. The same 3.6 picture was
"a disaster" to the tester at 95 and "way better" at 50.
  --black  how far black is lifted, 0 to 1. The usual .1 means "a bit high", which our pictures must stand. About .35 stands for the maker's 95.
  range    how far apart the light and dark parts still look on the wall. Under 22 fails.
  pale     how much looks nearly white. For comparing only: it is not a pass or fail.
Checked against the tester's two answers: 3.6 passes at 0 and .1 and fails at .35. LAMP, and how much 95 really lifts, are guesses. The wall has the last word.
"""
import sys
import numpy as np
from PIL import Image
WALL = np.array([.70, .55, .38])                       # the paint: tan, for the picture only
LAMP = .30 * np.array([1.12, .98, .74])                # warm lamps, next to the projector's white
EDGE = 60                                              # bare wall round the picture, to compare with
RANGE = 22

def light(c): return np.where(c <= .04045, c / 12.92, ((c + .055) / 1.055) ** 2.4)
def screen(c): c = np.clip(c, 0, 1); return np.where(c <= .0031308, c * 12.92, 1.055 * c ** (1 / 2.4) - .055)
def lab(c):
    m = np.array([[.4124, .3576, .1805], [.2126, .7152, .0722], [.0193, .1192, .9505]])
    y = c @ m.T / np.array([.9505, 1, 1.089])
    f = np.where(y > .008856, np.cbrt(y), 7.787 * y + 16 / 116)
    return 116 * f[..., 1] - 16, np.hypot(500 * (f[..., 0] - f[..., 1]), 200 * (f[..., 1] - f[..., 2]))
def shown(picture, black): return light(np.clip(np.asarray(picture.convert('RGB'), float) / 255 + black, 0, 1))

def judge(picture, black):
    bright, colour = lab((shown(picture.resize((320, 180), Image.BOX), black) + LAMP) / (1 + LAMP))        # the eye takes the projector's white on this wall as white
    return np.percentile(bright, 95) - np.percentile(bright, 5), ((bright > 70) & (colour < 28)).mean()

def on_wall(picture, black):
    seen = np.pad(shown(picture, black), ((EDGE, EDGE), (EDGE, EDGE), (0, 0))) + LAMP
    return Image.fromarray((screen(seen * WALL / (1 + LAMP.max()) / WALL.max() ** .75) * 255).round().astype('uint8'))

if __name__ == '__main__':
    a, black, bad = sys.argv[1:], .1, 0
    if a and a[0] == '--black': black, a = float(a[1]), a[2:]
    for i, o in zip(a[::2], a[1::2]):
        picture = Image.open(i)
        on_wall(picture, black).save(o)
        far, pale = judge(picture, black)
        bad += far < RANGE
        print(f'{i.split("/")[-1]:16s} range {far:3.0f}   pale {pale:4.0%}   {"FAILS" if far < RANGE else "ok"}')
    sys.exit(1 if bad else 0)
