"""The living room: walls, floor, furniture and small things."""
import math
import numpy as np
import bpy
from mathutils import Vector
from . import pictures
from .core import *   # noqa: F401,F403

ROOM_W, ROOM_D, ROOM_H = 4.4, 4.6, 2.5


def _wood():
    return mat('Wood', 'wood', .5)


def _wood_dark():
    return mat('Dark wood', 'wood_dark', .5)


def _uv_box(name, w, h, thick, front, edge, tile, parent=None, lift=0.):
    """A wall or floor: a plain block with a repeating picture on its good side."""
    b = Shape()
    b.add(slab(w, thick, h, .004, .003, .003, 2, 1), edge, T(0, thick / 2 + .001, 0))
    o = b.obj(name, parent)
    quad_uv(name + '_Surface', [(-w / 2, 0, 0), (w / 2, 0, 0), (w / 2, 0, h), (-w / 2, 0, h)], front, o)
    uv = bpy.data.objects[name + '_Surface'].data.uv_layers[0]
    for i, q in enumerate(((0, 0), (w, 0), (w, h), (0, h))):
        uv.data[i].uv = (q[0] / tile, q[1] / tile)
    return o


def _wall(name, w):
    c = begin(name)
    paper = image_mat('Wallpaper', pictures.wallpaper(), .9)
    o = _uv_box(name, w, ROOM_H, .10, paper, mat('Wall edge', '#f7f1e3', .85), .42)
    s = Shape()
    s.add(slab(w - .002, .016, .11, .001, .006, .001, 1, 3), mat('Skirting', '#fbfaf5', .5), T(0, -.008, 0))
    s.obj(name + '_Skirting', o)
    return c


def make_wall_back():
    """The wall that takes the picture. Origin: bottom middle of the papered side."""
    return _wall('WallBack', ROOM_W)


def make_wall_side():
    """The side wall. Same as the back wall but as long as the room is deep."""
    return _wall('WallSide', ROOM_D)


def make_floor():
    """Warm wooden floor. The top surface is at zero."""
    c = begin('Floor')
    m = image_mat('Floor boards', pictures.floor(), .48)
    b = Shape()
    b.add(slab(ROOM_W + .10, ROOM_D + .10, .08, .004, .003, .003, 2, 1), mat('Floor edge', '#b27f49', .6), T(.05, .05, -.081))
    o = b.obj('Floor')
    x, y = ROOM_W / 2, ROOM_D / 2
    quad_uv('Floor_Surface', [(-x, -y, 0), (x, -y, 0), (x, y, 0), (-x, y, 0)], m, o)
    uv = bpy.data.objects['Floor_Surface'].data.uv_layers[0]
    for i, q in enumerate(((0, 0), (ROOM_W, 0), (ROOM_W, ROOM_D), (0, ROOM_D))):
        uv.data[i].uv = (q[0] / 1.9, q[1] / 1.9)
    return c


SEAT = .365        # armchair seat height


def make_armchair():
    """The mustard armchair. Seat 365 mm high, so a character can sit in it."""
    c = begin('Armchair')
    m, d, pipe = mat('Armchair cloth', 'gold', .85), mat('Armchair cushion', '#f3c654', .85), mat('Armchair piping', 'gold_dark', .8)
    W, D = .90, .80
    s = Shape()
    s.add(slab(W - .12, D - .12, .20, .06, .03, .02, 5, 3), m, T(0, .01, .115))
    # arms: soft upright blocks with round tops
    for x in (-1, 1):
        s.add(slab(.150, .455, .70, .072, .035, .03, 8, 4), m, T(x * (W / 2 - .075), D / 2 - .065, .3425) @ FRONT)
        y0 = D / 2 - .065 - .70 + .004
        pts = [(x * (W / 2 - .075) + a, y0, z) for a, z in
               [(p[0], .3425 + p[1]) for p in _outline(.118, .423, .058, 7)]]
        s.add(tube(pts + pts[:1], .0045, 6, False), pipe)
    # back: tall, leaning, round shoulders
    lean = T(0, D / 2 - .165, .20) @ R(-10, 'X')
    s.add(slab(.70, .70, .165, .20, .06, .05, 9, 5), m, lean @ T(0, .08, .35) @ FRONT)
    s.add(slab(.565, .46, .09, .12, .045, .02, 8, 4), d, lean @ T(0, -.050, .425) @ FRONT)
    body = s.obj('Armchair')
    q = Shape()
    q.add(slab(.585, .570, .135, .07, .05, .045, 7, 5), d, T(0, 0, 0))
    pts = [(x, y, .0675) for x, y in _outline(.587, .572, .07, 6)]
    q.add(tube(pts + pts[:1], .0050, 6, False), pipe)
    q.obj('Armchair_Cushion', body, (0, -.075, SEAT - .135))
    q = Shape()
    q.add(slab(.36, .30, .115, .10, .052, .052, 7, 5), mat('Teal cloth', 'teal', .88), T(0, .0575, 0) @ FRONT)
    q.obj('Armchair_Pillow', body, (0, .055, SEAT + .165)).rotation_euler.x = math.radians(-12)
    f = Shape()
    for x in (-1, 1):
        for y in (-.31, .32):
            f.add(cyl(.019, .125, .003, 18, .027), _wood_dark(), T(x * .33, y, 0))
    f.obj('Armchair_Legs', body)
    return c


def _outline(w, d, r, seg):
    from .core import _rrect
    return _rrect(w, d, r, seg)


def make_second_chair():
    """A lighter chair for company: wooden frame, teal cushions."""
    c = begin('SecondChair')
    w = _wood()
    f = Shape()
    X, seat = .30, .30
    for x in (-X, X):
        f.add(rod((x, -.30, .016), (x * .98, -.25, .575), .016, .019, 14), w)
        f.add(rod((x, .36, .016), (x * .98, .16, .595), .016, .019, 14), w)
        f.add(slab(.055, .60, .026, .026, .010, .010, 6, 3), w, T(x * .985, -.045, .578) @ R(2, 'X'))
        f.add(rod((x, -.27, .30), (x, .24, .25), .014, None, 12), w)
        f.add(rod((x * .72, .20, .235), (x * .72, .43, .90), .015, .013, 12), w)
    for y, z in ((-.27, .30), (.23, .25)):
        f.add(rod((-X, y, z), (X, y, z), .014, None, 12), w)
    for t in (.35, .62, .97):
        f.add(rod((-X * .72, .20 + .23 * t, .235 + .665 * t), (X * .72, .20 + .23 * t, .235 + .665 * t), .010, None, 10), w)
    o = f.obj('SecondChair')
    t, p = mat('Teal cloth', 'teal', .88), mat('Teal piping', '#25645f', .85)
    q = Shape()
    q.add(slab(.52, .54, .105, .06, .042, .038, 6, 4), t)
    pts = [(x, y, .052) for x, y in _outline(.522, .542, .06, 5)]
    q.add(tube(pts + pts[:1], .0045, 6, False), p)
    q.obj('SecondChair_Seat', o, (0, -.035, .300)).rotation_euler.x = math.radians(-5)
    b = Shape()
    b.add(slab(.50, .52, .095, .07, .038, .03, 6, 4), t, FRONT)
    b.add(tube([(x, -.046, z) for x, z in _outline(.502, .522, .07, 5) + _outline(.502, .522, .07, 5)[:1]], .0045, 6, False), p)
    b.obj('SecondChair_Back', o, (0, .255, .655)).rotation_euler.x = math.radians(-19)
    return c


TABLE = .50


def make_side_table():
    """Round three-legged side table, 500 mm high, with a small scalloped cloth."""
    c = begin('SideTable')
    s = Shape()
    s.add(cyl(.235, .024, .008, 56, eseg=4), _wood(), T(0, 0, TABLE - .0255))
    s.add(cyl(.14, .03, .006, 32), _wood_dark(), T(0, 0, TABLE - .055))
    for i in range(3):
        a = TAU * i / 3 + .52
        s.add(rod((.10 * math.cos(a), .10 * math.sin(a), TABLE - .04), (.200 * math.cos(a), .200 * math.sin(a), .013), .018, .013, 16), _wood())
    o = s.obj('SideTable')
    n = 96
    k = Shape()
    rr = [.196 + .007 * abs(math.sin(8 * TAU * i / n)) for i in range(n)]
    rings = [[(r * q * math.cos(TAU * i / n), r * q * math.sin(TAU * i / n), z) for i, r in enumerate(rr)]
             for q, z in ((1, 0), (1, .0011), (.985, .0015))]
    from .core import _loft
    k.add(_loft(rings), mat('Table cloth', 'cream', .95))
    for i in range(16):
        a = TAU * (i + .5) / 16
        k.add(cyl(.0055, .0004, 0, 10), mat('Cloth pattern', 'pink', .9), T(.168 * math.cos(a), .168 * math.sin(a), .0014))
    k.obj('SideTable_Cloth', o, (0, 0, TABLE - .0015))
    return c


def make_lamp():
    """Floor lamp. In web pages the shade glows by itself; no light is included."""
    c = begin('Lamp')
    s = Shape()
    br = mat('Brass', '#c9a24e', .3, .85)
    s.add(cyl(.145, .022, .008, 48), br)
    s.add(cyl(.012, 1.36, .003, 18), br, T(0, 0, .015))
    s.add(ball(.022, .022, .022, 18, 10), br, T(0, 0, .035))
    o = s.obj('Lamp')
    k = Shape()
    shade = mat('Lamp shade', '#ffeccb', .9, emit=.42)
    k.add(lathe([(.200, 0), (.203, .001), (.130, .259), (.127, .260), (.127, .257), (.198, .003)] + [(.200, 0)], 48), shade)
    k.v = k.v[:-48]                                   # close the ring neatly
    k.f = [tuple(i if i < 288 else i - 288 for i in q) for q in k.f if len(q) == 4]
    k.m = k.m[:len(k.f)]
    k.add(ring(.2015, .0032, 48, 6), mat('Lamp trim', 'plum', .8), T(0, 0, .002))
    k.add(ring(.1285, .0028, 48, 6), mat('Lamp trim', 'plum', .8), T(0, 0, .259))
    k.add(ball(.038, .038, .045, 18, 10), mat('Bulb', '#fff3d6', .4, emit=2.2), T(0, 0, .13))
    for i in range(3):
        a = TAU * i / 3
        k.add(rod((0, 0, .235), (.130 * math.cos(a), .130 * math.sin(a), .250), .0025, None, 6), br)
    k.obj('Lamp_Shade', o, (0, 0, 1.24))
    empty('Lamp_LightSpot', o, (0, 0, 1.37), .05)
    return c


def make_rug():
    """Oval rug in the colours of our drawings."""
    c = begin('Rug')
    s = Shape()
    a, b, n = 1.32, .92, 96

    def oval(q, z):
        return [(a * q * math.cos(TAU * i / n), b * q * math.sin(TAU * i / n), z) for i in range(n)]
    from .core import _loft
    cols = ['rug', 'rug', 'cream', 'rug', '#d97f8b', 'rug', 'cream', 'rug', '#b34a60']
    edge = [1, .955, .905, .885, .72, .60, .46, .44, .30, 0.001]
    for i, col in enumerate(cols):
        z = .0125
        m = mat('Rug ' + col.strip('#'), col, .95)
        if i == 0:
            s.add(_loft([oval(.985, 0), oval(1, .004), oval(.995, .010), oval(edge[1], z)], True, False), m)
        else:
            s.add(_loft([oval(edge[i], z), oval(edge[i + 1], z)], False, i == len(cols) - 1), m)
    for i in range(64):                                 # stitched dashes
        t = TAU * i / 64
        if i % 2 == 0:
            pts = [(a * .80 * math.cos(t + k), b * .80 * math.sin(t + k), z + .001) for k in (0, .02, .04, .06)]
            s.add(tube(pts, 1, flat=(.022, .003)), mat('Rug cream', 'cream', .95))
    s.obj('Rug', sharp=50)
    return c


def make_plant():
    """A leafy pot plant."""
    c = begin('Plant')
    s = Shape()
    s.add(lathe([(.105, 0), (.112, .004), (.150, .235), (.158, .240), (.160, .268), (.155, .274), (.142, .274), (.138, .245), (0, .240)], 40),
          mat('Plant pot', 'cream', .55))
    s.add(ring(.1375, .0045, 40, 6), mat('Pot stripe', 'teal', .6), T(0, 0, .13))
    s.add(ring(.1445, .0045, 40, 6), mat('Pot stripe', 'teal', .6), T(0, 0, .185))
    s.add(cyl(.137, .006, 0, 32), mat('Soil', '#5a4634', .95), T(0, 0, .239))
    o = s.obj('Plant')
    rng = np.random.default_rng(11)
    greens = [mat('Leaf light', '#7fae55', .55), mat('Leaf mid', '#5f9447', .55), mat('Leaf deep', '#48793f', .55)]
    stem = mat('Stem', '#6a8f45', .7)
    k = Shape()
    for i in range(17):
        a = i * 2.399963
        out = .06 + .30 * (i / 16) ** .8
        z = 1.02 - .55 * (i / 16) + rng.uniform(-.04, .04)
        tip = Vector((out * math.cos(a), out * math.sin(a), z))
        base = Vector((.03 * math.cos(a), .03 * math.sin(a), .24))
        mid = base.lerp(tip, .55) + Vector((0, 0, .10)) - Vector((math.cos(a), math.sin(a), 0)) * out * .25
        k.add(tube(smooth_path([base, mid, tip], 5), .0045, 6), stem)
        k.add(_leaf(rng.uniform(.21, .27), rng.uniform(.105, .13)), greens[i % 3],
              T(*tip) @ R(math.degrees(a) + rng.uniform(-14, 14), 'Z') @ R(rng.uniform(8, 32) + 14 * i / 16, 'Y'))
    k.obj('Plant_Leaves', o, sharp=60)
    return c


def _leaf(L, W, n=9):
    """A thin arched leaf lying along +X."""
    top, bot = [], []
    for i in range(n + 1):
        t = i / n
        w = W / 2 * math.sin(math.pi * t ** .72) ** .85 if 0 < t < 1 else .0012
        x = L * t
        z = -.30 * L * t * t + .05 * L * math.sin(math.pi * t)
        row = [(x, w * k, z + abs(k) * w * .28) for k in (-1, -.5, 0, .5, 1)]
        top.append(row)
        bot.append([(a, b, c - .0022) for a, b, c in row])
    v, f = [p for r in top for p in r] + [p for r in bot for p in r], []
    N = 5 * (n + 1)
    for i in range(n):
        for j in range(4):
            a = i * 5 + j
            f.append((a, a + 5, a + 6, a + 1))
            f.append((N + a, N + a + 1, N + a + 6, N + a + 5))
        for j in (0, 4):
            a = i * 5 + j
            f.append((a, N + a, N + a + 5, a + 5) if j == 0 else (a, a + 5, N + a + 5, N + a))
    f.append(tuple(range(0, 5)) + tuple(N + j for j in range(4, -1, -1)))
    e = 5 * n
    f.append(tuple(e + j for j in range(4, -1, -1)) + tuple(N + e + j for j in range(5)))
    return v, f


def make_picture_frames():
    """Three frames with our own little landscapes. Hang the group or move each one."""
    c = begin('PictureFrames')
    root = empty('PictureFrames', None, (0, 0, 0), .1)
    arts = [('A', .46, .36, (-.36, .10), 'wood', 21, ('#bfe0ee', '#fff1cf')),
            ('B', .30, .38, (.14, .16), 'plum', 33, ('#f7c9a8', '#fdf0cf')),
            ('C', .28, .26, (.50, .06), 'teal', 44, ('#cfe3f4', '#fbeecb'))]
    for tag, w, h, (x, z), col, seed, sky in arts:
        s = Shape()
        fr, b = mat('Frame ' + col, col, .5), .026
        for sx, sz, ww, hh in ((0, h / 2, w, b), (0, -h / 2, w, b), (-w / 2, 0, b, h), (w / 2, 0, b, h)):
            flat = sz != 0
            s.add(slab(ww + (b if flat else 0), hh - (0 if flat else b * .6), .024 - (0 if flat else .0008), .006, .006, .001, 3, 3), fr, T(sx, 0, sz) @ FRONT)
        s.add(slab(w, h, .010, .001, .001, .001, 1, 1), mat('Mount', '#fffaf0', .9), FRONT)
        o = s.obj('Frame_' + tag, root, (x, 0, z + h / 2))
        k = .045
        W, H = w / 2 - k, h / 2 - k
        quad_uv('Frame_' + tag + '_Picture', [(-W, -.0115, -H), (W, -.0115, -H), (W, -.0115, H), (-W, -.0115, H)],
                image_mat('Frame picture ' + tag, pictures.hills(int(384 * w / .46), int(384 * h / .46), f'art{tag}.jpg', seed, sky), .7), o)
    return c


def make_window():
    """A daylight window with curtains. Origin: bottom middle, on the wall."""
    c = begin('Window')
    w, h = 1.05, 1.15
    s = Shape()
    wh = mat('Window paint', '#fcfbf7', .45)
    for x, z, ww, hh in ((0, h, w + .09, .07), (0, 0, w + .09, .07), (-w / 2, h / 2, .07, h), (w / 2, h / 2, .07, h)):
        s.add(slab(ww, hh, .045, .006, .006, .001, 2, 2), wh, T(x, 0, z) @ FRONT)
    s.add(slab(.030, h, .030, .004, .004, .001, 2, 2), wh, T(0, 0, h / 2) @ FRONT)
    s.add(slab(w, .030, .028, .004, .004, .001, 2, 2), wh, T(0, 0, h * .56) @ FRONT)
    s.add(slab(w + .22, .13, .030, .008, .008, .004, 2, 2), wh, T(0, -.065, -.062))
    o = s.obj('Window')
    x = w / 2
    quad_uv('Window_View', [(-x, -.006, 0), (x, -.006, 0), (x, -.006, h), (-x, -.006, h)],
            image_mat('Window view', pictures.hills(512, 560, 'view.jpg', 14, ('#a8d6f2', '#fdf6df'), sun=(.25, .2), sun_col='#fff6d8'), emit=1.0), o)
    # curtains on a rail
    r = Shape()
    r.add(rod((-w / 2 - .26, -.085, h + .13), (w / 2 + .26, -.085, h + .13), .010, None, 12), _wood_dark())
    for q in (-1, 1):
        r.add(ball(.020, seg=14, rings=8), _wood_dark(), T(q * (w / 2 + .275), -.085, h + .13))
    r.obj('Window_Rail', o)
    cloth = mat('Curtain', '#e8a4a0', .9)
    from .core import _loft
    for q, tag in ((-1, 'L'), (1, 'R')):
        k = Shape()
        n, rows = 56, 9
        top, H = h + .118, h + .30
        rings = []
        for i in range(rows):
            t = i / (rows - 1)
            half = .15 - .035 * math.sin(math.pi * min(1, t * 1.25)) if t < .8 else .15 - .035 * math.sin(math.pi) + .012 * (t - .8)
            a = [(-half + 2 * half * j / n, -.085 + (.018 + .008 * t) * math.sin(j / n * TAU * 6.5), top - H * t) for j in range(n + 1)]
            rings.append(a + [(px, py + .004, pz) for px, py, pz in reversed(a)])
        k.add(_loft(rings), cloth)
        k.obj('Window_Curtain_' + tag, o, (q * (w / 2 + .11), 0, 0), sharp=70)
    return c


def make_wool_ball():
    """A ball of teal wool with a loose end."""
    c = begin('WoolBall')
    r = .055
    s = Shape()
    a, b = mat('Wool', 'teal', .95), mat('Wool light', '#4d9a92', .95)
    s.add(ball(r * .955, seg=24, rings=14), a, T(0, 0, r))
    rng = np.random.default_rng(5)
    for i in range(26):
        ax = Vector(rng.normal(size=3)).normalized()
        rot = Vector((0, 0, 1)).rotation_difference(ax).to_matrix().to_4x4()
        off = rng.uniform(-.5, .5) * r
        s.add(ring(math.sqrt((r * .955) ** 2 - off * off), .0030, 22, 5), b if i % 3 == 0 else a, T(0, 0, r) @ rot @ T(0, 0, off))
    pts = smooth_path([(.02, -.050, .030), (.05, -.066, .006), (.10, -.055, .003), (.15, -.10, .003), (.21, -.085, .003), (.25, -.12, .003)], 6)
    s.add(tube(pts, .0030, 6), a)
    s.obj('WoolBall', sharp=60)
    return c


def make_mug():
    """A mug of tea."""
    c = begin('Mug')
    s = Shape()
    m = mat('Mug', 'cream', .3)
    r, h = .040, .092
    s.add(lathe([(.030, 0), (.034, .002), (r, .012), (r, h - .002), (r - .0015, h), (r - .0035, h - .001), (r - .0040, h - .012), (0, h - .012)], 40), m)
    s.add(tube(smooth_path([(r - .002, 0, .072), (r + .022, 0, .070), (r + .027, 0, .046), (r + .015, 0, .024), (r - .002, 0, .022)], 6), .0055, 10), m)
    s.add(cyl(r - .0040, .0006, 0, 32), mat('Tea', '#a8683a', .15), T(0, 0, h - .0125))
    s.add(plate(heart(.017), .0012), mat('Plum paint', 'plum', .5), T(0, 0, .048), lambda p: Vector((p.x, p.y * 1.0 - math.sqrt(max(r * r - p.x * p.x, 0)) + .0004, p.z)))
    s.obj('Mug')
    return c


def heart(k):
    pts = []
    for i in range(28):
        t = TAU * i / 28
        pts.append((k * math.sin(t) ** 3, k * (13 * math.cos(t) - 5 * math.cos(2 * t) - 2 * math.cos(3 * t) - math.cos(4 * t)) / 16))
    return pts
