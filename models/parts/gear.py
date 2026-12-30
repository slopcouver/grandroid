"""The equipment: projector, remotes, board, tablet, phone and wall picture."""
import math
import bpy
from mathutils import Matrix, Vector
from . import pictures
from .core import *   # noqa: F401,F403

UP = R(-90, 'X')      # turns a plate() so its face looks up
LENS_HEIGHT = .0890   # projector lens above the table, in metres


def _white():
    return mat('White plastic', '#eceeec', .32)


def _pale():
    return mat('Pale grey plastic', '#d5d9dc', .4)


def _mid():
    return mat('Grey plastic', '#8f989f', .45)


def _dark():
    return mat('Dark plastic', '#20262c', .42)


def _black_glass():
    return mat('Black glass', '#0b0d10', .08)


# ------------------------------------------------------------ projector
def make_projector():
    """Small round-bodied projector. Turn 'Projector_Body' to aim it up or down."""
    c = begin('Projector')
    r, L, wall = .0504, .1010, .0046
    stand = Shape()
    xs = .0553 - wall / 2
    z0, bend = .0035 + wall / 2, .022
    path = [(-xs, 0, LENS_HEIGHT)]
    path += [(-xs + bend - bend * math.cos(a), 0, z0 + bend - bend * math.sin(a))
             for a in (i / 8 * TAU / 4 for i in range(9))]
    path += [(xs - bend + bend * math.sin(a), 0, z0 + bend - bend * math.cos(a))
             for a in (i / 8 * TAU / 4 for i in range(9))]
    path += [(xs, 0, LENS_HEIGHT)]
    stand.add(tube(path, 1, up=(0, 1, 0), flat=(wall, .046)), _pale())
    for s in (-1, 1):
        stand.add(cyl(.0236, wall + .0008, .0012, 40), _pale(), T(s * xs - wall / 2 - .0004, 0, LENS_HEIGHT) @ R(90, 'Y'))
        stand.add(cyl(.0085, .0012, .0004, 28), _mid(), T(s * .0560 - (.0010 if s > 0 else .0002), 0, LENS_HEIGHT) @ R(90, 'Y'))
    stand.add(slab(.074, .080, .0045, .026, .0012, .0004, 8), _pale(), T(0, 0, .0008))
    stand.add(slab(.066, .072, .0012, .023, .0002, .0002, 8), _dark())
    root = stand.obj('Projector_Stand')

    b = Shape()
    e = .0085
    prof = [(0, 0), (r - .012, 0)]
    prof += [(r - e + e * math.sin(a), e - e * math.cos(a)) for a in (i / 5 * TAU / 4 for i in range(6))]
    prof += [(r, L * .5)]
    prof += [(r - .005 + .005 * math.cos(a), L - .005 + .005 * math.sin(a)) for a in (i / 4 * TAU / 4 for i in range(5))]
    prof += [(r - .0066, L), (r - .0072, L - .0022), (0, L - .0022)]
    back = T(0, L / 2, 0) @ FRONT            # local z=0 is the back, z=L the front
    b.add(lathe(prof, 72), _white(), back)
    # front: dark glass panel, lens ring and lens
    b.add(cyl(r - .0076, .0014, .0005, 64), _black_glass(), back @ T(0, 0, L - .0024))
    b.add(lathe([(.0165, 0), (.0215, 0), (.0215, .0022), (.0205, .0032), (.0182, .0032), (.0165, .0006)], 48),
          mat('Lens ring', '#3a424a', .25, .7), back @ T(0, 0, L - .0020))
    b.add(lathe([(.0168, 0)] + [(.0168 * math.cos(a), .0030 * math.sin(a)) for a in (i / 6 * TAU / 4 for i in range(7))], 40),
          mat('Lens', '#27356e', .04, coat=1), back @ T(0, 0, L - .0016))
    b.add(cyl(.0022, .0006, 0, 14), mat('Sensor', '#4a1f28', .2), back @ T(.030, 0, L - .0012))
    # focus slider on top, near the front
    b.add(slab(.022, .009, .0012, .0044, .0004), _pale(), T(0, -.030, r - .0004))
    b.add(slab(.006, .006, .0032, .0028, .0008), _mid(), T(.003, -.030, r - .0004))
    # rows of small vents round the body, behind the middle
    for row, y in enumerate((.026, .032, .038)):
        for i in range(40):
            a = TAU * (i + .5 * (row % 2)) / 40
            if abs(math.sin(a)) > .30:        # leave the sides clear for the stand
                b.add(slab(.0042, .0022, .0006, .001, .0002, cseg=2, eseg=1), _dark(),
                      R(math.degrees(a) - 90, 'Y').inverted() @ T(0, y, r - .0002))
    # back: recessed grille ring, sockets and power button
    rear = T(0, L / 2, 0) @ R(-90, 'X')
    b.add(ring(.0365, .0007, 56, 6), _pale(), rear)
    for x, z, w, h, col in ((-.012, -.012, .0155, .006, _dark()), (.011, -.012, .0135, .0062, _dark())):
        b.add(slab(w + .003, h + .003, .0005, .0016, .0002, cseg=3), _pale(), rear @ T(x, -z, 0))
        b.add(slab(w, h, .0009, .0009, .0002, cseg=3), col, rear @ T(x, -z, 0))
    b.add(slab(.0100, .0028, .0012, .0002, .0001, cseg=1), mat('Socket insert', '#4b6ea8', .5), rear @ T(.011, .0135, 0))
    b.add(slab(.0110, .0022, .0012, .0002, .0001, cseg=1), _mid(), rear @ T(-.012, .0115, 0))
    for x, rr in ((-.011, .0036), (.011, .0042)):
        b.add(ring(rr, .0007, 28, 6), _pale(), rear @ T(x, .024, .0003))
        b.add(cyl(rr - .0006, .0007, 0, 24), _dark(), rear @ T(x, .024, 0))
    b.add(cyl(.0068, .0016, .0006, 32), _pale(), rear @ T(0, -.014, 0))
    b.add(cyl(.0012, .0019, .0002, 12), mat('Status light', '#7fd46a', .4, emit=1.2), rear @ T(0, -.014, 0))
    body = b.obj('Projector_Body', root, (0, 0, LENS_HEIGHT))
    empty('Projector_Lens', body, (0, -L / 2, 0), .02)
    return c


def make_projector_remote():
    """The projector's own little remote: a round pad and a few plain buttons."""
    c = begin('ProjectorRemote')
    s = Shape()
    w, L, h = .038, .115, .0135
    s.add(slab(w, L, h, .012, .0035, .005, 8, 4), _dark())
    grey = mat('Remote button', '#5d6871', .5)
    z = h - .0003
    s.add(cyl(.0042, .0014, .0005, 24), mat('Power button', '#c8443a', .45), T(-.010, -.047, z))
    s.add(cyl(.0042, .0014, .0005, 24), grey, T(.010, -.047, z))
    s.add(lathe([(.0072, 0), (.0150, 0), (.0150, .0010), (.0142, .0018), (.0080, .0012), (.0072, .0004)], 48), grey, T(0, -.024, z))
    s.add(cyl(.0062, .0019, .0006, 32), mat('Remote centre', '#e8ebec', .45), T(0, -.024, z))
    for a in range(4):
        s.add(cyl(.0008, .0004, 0, 8), mat('Remote centre', '#e8ebec', .45), T(0, -.024, z + .0014) @ R(90 * a, 'Z') @ T(.0118, 0, 0))
    for x in (-.0105, 0, .0105):
        s.add(slab(.0078, .0062, .0014, .0028, .0005), grey, T(x, .001, z))
    for x in (-.0095, .0095):
        s.add(slab(.0085, .0175, .0016, .0040, .0006), grey, T(x, .0185, z))
    s.add(slab(.0078, .0062, .0014, .0028, .0005), grey, T(0, .0185, z))
    s.add(slab(.010, .0008, .0012, .003, .0003), _black_glass(), T(0, -L / 2, h / 2 - .0006) @ FRONT)
    s.obj('ProjectorRemote')
    return c


# ------------------------------------------------------------ Wii controllers
def make_wii_remote():
    """Wii Remote lying on its back: buttons up, pointing end towards the front."""
    c = begin('WiiRemote')
    w, L, h = .0362, .1465, .0292
    front = -L / 2
    s = Shape()
    s.add(slab(w, h, L, .0072, .0022, cseg=5), _white(), T(0, L / 2, h / 2) @ FRONT)
    body = s.obj('WiiRemote')
    # scoop underneath for the trigger finger
    k = Shape()
    k.add(tube([(-.03, front + .047, -.0060), (.03, front + .047, -.0060)], .0150, 40, False), _pale())
    boolean(body, k.obj('_scoop'))
    s = Shape()
    z = h - .0004
    grey = mat('Controller button', '#d9dee2', .3)
    line = mat('Controller shadow line', '#8d969e', .5)
    # pointing end: dark window
    s.add(slab(.0205, .0125, .0010, .0030, .0004), _black_glass(), T(0, front + .0004, h / 2 + .0035) @ FRONT)
    s.add(cyl(.0036, .0014, .0005, 24), mat('Controller power', '#d86a60', .4), T(-.0105, front + .0115, z))
    a, b = .0033, .0098
    cross = [(a, a), (b, a), (b, -a), (a, -a), (a, -b), (-a, -b), (-a, -a), (-b, -a), (-b, a), (-a, a), (-a, b), (a, b)]
    cross = cross[::-1]
    k2 = 1.09
    s.add(plate([(x * k2, y * k2) for x, y in cross], .0006), line, T(0, front + .0265, z) @ UP)
    s.add(plate(cross, .0028, .0007), grey, T(0, front + .0265, z) @ UP)
    s.add(ring(.0064, .0006, 36, 6), line, T(0, front + .0485, z + .0003))
    s.add(cyl(.0060, .0026, .0010, 36), mat('Clear button', '#dfe6ec', .08, coat=1), T(0, front + .0485, z))
    for x in (-.0108, 0, .0108):
        s.add(ring(.0033, .0004, 24, 6), line, T(x, front + .0715, z + .0003))
        s.add(cyl(.0031, .0014, .0005, 24), grey, T(x, front + .0715, z))
    for i in range(5):                        # speaker holes
        for j in range(3 if i % 2 else 4):
            s.add(cyl(.0007, .0005, 0, 8), _dark(), T((j - (1 if i % 2 else 1.5)) * .0036, front + .0835 + i * .0024, z))
    for y in (.1085, .1205):
        s.add(ring(.0044, .0005, 28, 6), line, T(0, front + y, z + .0003))
        s.add(cyl(.0042, .0016, .0006, 28), grey, T(0, front + y, z))
    for i in range(4):                        # four small lights
        s.add(slab(.0026, .0026, .0006, .0004, .0001, cseg=1, eseg=1),
              mat('Controller light', '#5aa9e6', .3, emit=1.5) if i == 0 else line, T((i - 1.5) * .0062, front + .1345, z))
    # trigger, sitting in the scoop
    s.add(slab(.0205, .0185, .0075, .0060, .0026, .002), grey, T(0, front + .0455, .0088) @ R(180, 'X') @ R(6, 'X'))
    # battery cover line and rear socket
    s.add(slab(.0008, .068, .0004, .0002, .0001, cseg=1, eseg=1), line, T(-.0125, front + .102, .0001) @ T(0, 0, -.0002))
    s.add(slab(.0008, .068, .0004, .0002, .0001, cseg=1, eseg=1), line, T(.0125, front + .102, -.0001))
    s.add(slab(.0205, .0105, .0006, .0018, .0002), _dark(), T(0, L / 2 - .0001, h / 2 - .003) @ R(-90, 'X'))
    s.obj('WiiRemote_Buttons', body)
    empty('WiiRemote_Socket', body, (0, L / 2, h / 2 - .003), .02)
    empty('WiiRemote_StrapHole', body, (.012, L / 2, h / 2 + .006), .01)
    # optional wrist strap
    g = mat('Strap cord', '#c3cad0', .8)
    cord('WiiRemote_Strap', [(.012, .074, .019), (.013, .086, .010), (.018, .105, .0030), (.030, .125, .0030),
                             (.052, .150, .0030), (.082, .160, .0030), (.108, .140, .0030), (.112, .108, .0030),
                             (.092, .082, .0030), (.064, .086, .0030), (.040, .108, .0030), (.030, .1245, .0042)], .0014, g, body, 5, 2)
    k = Shape()
    k.add(slab(.011, .017, .008, .0035, .002), _pale(), T(.030, .125, -.0) @ R(-38, 'Z'))
    k.obj('WiiRemote_StrapSlider', body)
    return c


def make_nunchuk():
    """Nunchuk lying flat: stick up, two buttons at the front, cable at the back.

    'Nunchuk_Stick' tilts. Move 'Nunchuk_Plug' and the end of the cable follows;
    connect_nunchuk() below plugs it into a Wii Remote and re-lays the cable.
    """
    c = begin('Nunchuk')
    sec = [(-.0565, .0085, .0095, .0185), (-.0552, .0138, .0050, .0236), (-.0520, .0170, .0020, .0264),
           (-.0450, .0187, .0003, .0277), (-.0330, .0190, 0, .0280), (-.0180, .0180, 0, .0274),
           (-.0020, .0162, 0, .0257), (.0160, .0140, .0010, .0235), (.0340, .0121, .0022, .0212),
           (.0480, .0104, .0036, .0192), (.0545, .0076, .0056, .0170), (.0565, .0040, .0080, .0144)]
    sec = [(y * .955, a, b, e) for y, a, b, e in sec]
    rings = []
    for y, hw, z0, z1 in sec:
        row = []
        for j in range(36):
            a = TAU * j / 36
            e = 2 / 2.35
            row.append((hw * math.copysign(abs(math.cos(a)) ** e, math.cos(a)), y,
                        (z0 + z1) / 2 + (z1 - z0) / 2 * math.copysign(abs(math.sin(a)) ** e, math.sin(a))))
        rings.append(row)
    s = Shape()
    from .core import _loft
    s.add(_loft(rings), _white())
    line = mat('Controller shadow line', '#8d969e', .5)
    grey = mat('Controller button', '#d9dee2', .3)
    gate = T(0, -.034, .0272)
    s.add(lathe([(.0128, -.003), (.0134, .0002), (.0126, .0010), (.0104, .0009), (.0098, .0004)], 8), _pale(), gate @ R(22.5, 'Z'))
    s.add(cyl(.0100, .0010, .0002, 32), _dark(), gate @ T(0, 0, .0002))
    # small round button above, larger one below
    s.add(cyl(.0052, .0030, .0010, 28), grey, T(0, -.0523, .0198) @ R(82, 'X'))
    s.add(slab(.0170, .0095, .0040, .0035, .0012), grey, T(0, -.0521, .0098) @ R(94, 'X'))
    s.add(cyl(.0032, .006, .001, 16), _pale(), T(0, .0515, .0112) @ R(-90, 'X'))
    body = s.obj('Nunchuk')
    k = Shape()
    k.add(cyl(.0040, .0050, 0, 20), _pale(), T(0, 0, 0))
    k.add(lathe([(.0055, .0030), (.0086, .0042), (.0092, .0058), (.0084, .0078), (.0066, .0072), (.0030, .0062), (0, .0060)], 36), _pale())
    k.obj('Nunchuk_Stick', body, (0, -.034, .0292 - .0000))
    # plug: tongue points along -Y, into the Remote
    p = Shape()
    p.add(slab(.0215, .0125, .0260, .0035, .0016), _white(), T(0, .0262, 0) @ FRONT)
    p.add(slab(.0170, .0075, .0060, .0010, .0004), _dark(), T(0, .0004, 0) @ FRONT)
    p.add(cyl(.0030, .0060, .0008, 14), _pale(), T(0, .0258, 0) @ R(-90, 'X'))
    plug = p.obj('Nunchuk_Plug', body)
    cable = cord('Nunchuk_Cable', [(0, 0, 0), (1, 0, 0)], .0021, mat('Cable', '#dfe2e4', .55), body, 5, 2)
    # at rest: two easy loops beside the handset
    pts = [(0, .0565, .0112), (.001, .0800, .0050), (.018, .1120, .0024)]
    for i in range(21):
        a = math.radians(120 - 43.5 * i)
        rr = .056 + .0045 * math.sin(i * 1.7)
        pts.append((.075 + rr * math.cos(a), .075 + rr * math.sin(a), .0022 + .0043 * i / 9))
    plug.matrix_basis = T(.050, -.036, .0064) @ R(-52, 'Z')
    _lay_cable(cable, plug, pts)
    empty('Nunchuk_CableStart', body, (0, .0565, .0112), .01)
    return c


def _lay_cable(cable, plug, pts):
    """Lay the cable through pts (in the Nunchuk's own space) and into the plug."""
    end = plug.matrix_basis
    pts = [Vector(p) for p in pts] + [end @ Vector((0, .040, 0)), end @ Vector((0, .0310, 0))]
    set_cord(cable.data, pts)
    n = len(pts)
    cable.modifiers.clear()
    m = cable.modifiers.new('Follow the plug', 'HOOK')
    m.object = plug
    m.falloff_type = 'NONE'
    m.matrix_inverse = world(plug).inverted() @ world(cable)
    m.vertex_indices_set(list(range(3 * (n - 2), 3 * n)))


def connect_nunchuk(nunchuk, remote, sag=.18, side=(0, 0, 0)):
    """Plug a Nunchuk into a Wii Remote and let the cable hang between them."""
    nk = part(nunchuk, 'Nunchuk')
    plug, cable = part(nunchuk, 'Nunchuk_Plug'), part(nunchuk, 'Nunchuk_Cable')
    set_world(plug, world(part(remote, 'WiiRemote_Socket')))
    inv = world(nk).inverted()
    a, a1 = world(nk) @ Vector((0, .0565, .0112)), world(nk) @ Vector((0, .085, .0100))
    b, b1 = world(plug) @ Vector((0, .031, 0)), world(plug) @ Vector((0, .060, 0))
    pts = [a, a1]
    for t in (.2, .4, .6, .8):
        p = a1.lerp(b1, t) + Vector(side) * math.sin(math.pi * t)
        p.z -= sag * math.sin(math.pi * t) ** .8
        pts.append(p)
    pts.append(b1)
    _lay_cable(cable, plug, [inv @ p for p in pts])


def make_balance_board():
    """Wii Balance Board. The edge with the power button (+Y) faces away from the picture."""
    c = begin('BalanceBoard')
    w, d, h, foot = .511, .3142, .0532, .0125
    s = Shape()
    top = h - .0010
    s.add(slab(w, d, top - foot, .046, .0085, .0100, 9, 4), mat('Board white', '#f2f3f1', .42), T(0, 0, foot))
    s.add(slab(w - .05, d - .05, .004, .034, .001, .001, 8, 1), _pale(), T(0, 0, foot - .0018))
    pad, edge = mat('Board foot pad', '#dbe0e3', .7), mat('Board pad outline', '#98a3ad', .6)
    for x in (-1, 1):
        s.add(slab(.2260, .2660, .0006, .0200, .0002, .0001, 7, 1), edge, T(x * .1155, 0, top - .0002))
        s.add(slab(.2212, .2612, .0010, .0178, .0003, .0001, 7, 1), pad, T(x * .1155, 0, top))
        s.add(slab(.0022, .2300, .0012, .0008, .0002, .0001, 1, 1), edge, T(x * .1155, 0, top - .0001))
        s.add(slab(.1900, .0022, .0012, .0008, .0002, .0001, 1, 1), edge, T(x * .1155, 0, top - .0001))
    rear = T(0, d / 2 - .0008, foot + .0195) @ R(-90, 'X')
    s.add(cyl(.0085, .0014, .0005, 32), _pale(), rear)
    s.add(cyl(.0060, .0026, .0008, 28), mat('Controller button', '#d9dee2', .3), rear)
    s.add(cyl(.0017, .0030, .0003, 12), mat('Controller light', '#5aa9e6', .3, emit=1.5), rear)
    board = s.obj('BalanceBoard')
    f = Shape()
    for x in (-1, 1):
        for y in (-1, 1):
            f.add(cyl(.0235, foot, .0025, 32), _mid(), T(x * .196, y * .099, 0))
    f.obj('BalanceBoard_Feet', board)
    empty('BalanceBoard_LeftFoot', board, (.1155, 0, h), .05)      # as the person sees it, facing -Y
    empty('BalanceBoard_RightFoot', board, (-.1155, 0, h), .05)
    return c


# ------------------------------------------------------------ tablet and phone
def _slate(name, w, d, h, corner, border, picture, case):
    c = begin(name)
    s = Shape()
    s.add(slab(w, d, h, corner, .0022, .0026, 8, 3), case)
    s.add(slab(w - .0030, d - .0030, .0006, corner - .0014, .0003, .0001, 8, 1), _black_glass(), T(0, 0, h - .0003))
    s.add(cyl(.0014, .0003, 0, 12), mat('Lens', '#27356e', .04, coat=1), T(0, d / 2 - border * .5, h + .0002))
    k = min(w, d) * .11
    s.add(slab(k, k, .0012, k * .3, .0004, .0004, 4, 1), case, T(-w / 2 + k * .9, d / 2 - k * .9, -.0008))
    body = s.obj(name)
    x, y = w / 2 - border, d / 2 - border
    z = h + .0005
    rounded_picture(name + '_Screen', 2 * x, 2 * y, corner - border * .6, z,
                    image_mat(name + ' screen', picture, .15, .9), body)
    return c


def make_tablet():
    """A plain 11-inch tablet lying face up. Swap the picture in 'Tablet screen'."""
    return _slate('Tablet', .2486, .1795, .0070, .0120, .0085,
                  pictures.hills(768, 536, 'tablet.jpg', 5), mat('Tablet case', '#b9c0c6', .35, .6))


def make_phone():
    """A plain phone lying face up. Swap the picture in 'Phone screen'."""
    return _slate('Phone', .0715, .1476, .0078, .0110, .0036,
                  pictures.hills(384, 838, 'phone.jpg', 9), mat('Phone case', '#2f7f7a', .35, .2))


# ------------------------------------------------------------ picture on the wall
SCREEN_W, SCREEN_H = 1.771, .996             # an 80-inch picture


def make_screen(picture='home', name='Screen'):
    """The projected picture. The origin is the middle of its bottom edge, on the wall."""
    c = begin(name)
    x = SCREEN_W / 2
    quad_uv('Screen', [(-x, -.004, 0), (x, -.004, 0), (x, -.004, SCREEN_H), (-x, -.004, SCREEN_H)],
            image_mat('Screen picture', pictures.screen(picture), emit=1.0))
    return c


def beam_mesh(name, lens, corners):
    """A soft see-through cone of light from the lens to the picture's corners."""
    lens = Vector(lens)
    v, f, uvs = [], [], []
    mid = sum((Vector(q) for q in corners), Vector()) / 4
    for i in range(4):
        a, b = Vector(corners[i]), Vector(corners[(i + 1) % 4])
        o = len(v)
        near = [lens + (p - mid).normalized() * .012 for p in (a, b)]
        v += [near[0], near[1], b, a]
        f.append((o, o + 1, o + 2, o + 3))
        uvs += [(0, 1), (1, 1), (1, 0), (0, 0)]
    me = bpy.data.meshes.new(name)
    me.from_pydata([tuple(p) for p in v], [], f)
    uv = me.uv_layers.new(name='UVMap')
    for i, q in enumerate(uvs):
        uv.data[i].uv = q
    m = image_mat('Light beam', pictures.beam(), emit=1.0, use_alpha=True)
    me.materials.append(m)
    return me


def make_light_beam():
    """A stand-alone beam: lens at the origin's height, picture 2.2 m in front."""
    c = begin('LightBeam')
    x, y = SCREEN_W / 2, -2.2
    me = beam_mesh('LightBeam', (0, 0, LENS_HEIGHT), [(-x, y, .42), (x, y, .42), (x, y, .42 + SCREEN_H), (-x, y, .42 + SCREEN_H)])
    link(bpy.data.objects.new('LightBeam', me))
    return c
