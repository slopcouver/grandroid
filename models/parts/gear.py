"""The equipment: projector, remotes, board, tablet, phone and wall picture."""
import math
import bpy
from mathutils import Matrix, Vector
from . import pictures
from .core import *   # noqa: F401,F403
from .core import _loft, _rrect

UP = R(-90, 'X')      # turns a plate() so its face looks up
LENS_HEIGHT = .0680   # the projector's hinge, and so its lens when level, above the table, in metres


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
# Measured from photographs of a real one: its sockets gave the scale, and three views together the length.
BODY_R, BODY_L = .0450, .1420
BODY_BACK = .0420                    # from the hinge to the back of the tube
SOCKET = Vector((-.0315, BODY_BACK, .0010))   # where the power lead goes in


def _arc_band(r0, r1, z0, z1, half, seg=40):
    """A curved block between two radii, centred on +Y. half is half its angle in degrees."""
    rings = []
    for i in range(seg + 1):
        a = math.radians(90 - half + 2 * half * i / seg)
        c, s = math.cos(a), math.sin(a)
        rings.append([(r0 * c, r0 * s, z0), (r1 * c, r1 * s, z0), (r1 * c, r1 * s, z1), (r0 * c, r0 * s, z1)])
    return _loft(rings)


def _hoop(profile, seg=64):
    """A ring with any cross-section: like lathe(), but open in the middle."""
    rings = [[(q * math.cos(TAU * j / seg), q * math.sin(TAU * j / seg), z) for j in range(seg)] for q, z in profile]
    return _loft(rings + [rings[0]], False, False)


def make_projector():
    """Tube-shaped projector on two slim arms and a round foot. Turn 'Projector_Body' to aim it up or down."""
    c = begin('Projector')
    r, L = BODY_R, BODY_L
    white = mat('Projector white', '#efefec', .42)
    pad = mat('Foot grey', '#a9b4bc', .6)
    grille = mat('Grille black', '#26292d', .42)
    slot = mat('Grille slots', '#1e2125', .6)
    hole = mat('Hole black', '#040506', .9)

    # foot and arms
    foot, gap, thick = .0505, .0460, .0045
    stand = Shape()
    stand.add(lathe([(0, .0008), (foot - .0012, .0008), (foot, .0020), (foot, .0074), (foot - .0010, .0085),
                     (foot - .0040, .0085), (foot - .0044, .0079), (0, .0079)], 72), white)
    stand.add(cyl(foot - .0046, .0004, 0, 64), pad, T(0, 0, .0078))
    stand.add(cyl(foot - .0022, .0010, .0002, 64), pad)
    stand.add(_hoop([(.0034, -.0001), (.0048, -.0001), (.0048, .0006), (.0034, .0006)], 24), mat('Brass', '#b8934a', .3, 1), T(0, 0, 0))
    h, w = LENS_HEIGHT, .0075
    arm = [(-w, .0030), (w, .0030)] + [(w * math.cos(a), h + w * math.sin(a)) for a in (i / 16 * TAU / 2 for i in range(17))]
    for s in (-1, 1):
        stand.add(plate(arm, thick, .0008), white, T(s * gap, 0, 0) @ R(90 * s, 'Z'))
        stand.add(cyl(.0056, .0003, .0001, 32), mat('Pale grey plastic', '#d5d9dc', .4), T(s * (gap + thick - .0001), 0, h) @ R(90 * s, 'Y'))
        stand.add(cyl(.0066, gap - r + .0030, 0, 28), white, T(s * (r - .0025), 0, h) @ R(90 * s, 'Y'))
    root = stand.obj('Projector_Stand')

    # the tube: a white shell with a slot for the focus wheel and cut-through vents at the back
    back = T(0, BODY_BACK, 0) @ FRONT                  # z=0 is the back, z=L the front, y is up
    rear = T(0, BODY_BACK, 0) @ R(180, 'Z') @ FRONT    # seen from behind: x is right, y is up, z comes towards you
    shell = Shape()
    lip, e = .0023, .0012
    shell.add(lathe([(0, .0008), (r - .0026, .0008), (r - .0026, .0002), (r - .0020, 0), (r - e, 0), (r - .0003, .0004), (r, e),
                     (r, L - .0006), (r - .0006, L), (r - lip, L), (r - lip, L - .0016), (.0210, L - .0016),
                     (.0210, L - .0240), (0, L - .0240)], 96), white, back)
    body = shell.obj('Projector_Body', root, (0, 0, h))
    cut = Shape()
    cut.add(_arc_band(.0370, .0480, L - .0142, L - .0030, 48.5), white, back)
    vents = [(.0205 - .00412 * i, -.0076, .0550) for i in range(11)] + [(-.0247 - .0042 * i, -.0005, .0290) for i in range(4)]
    for u, v, tall in vents:
        cut.add(slab(.0019, tall, .0060, .0009, 0, cseg=4, eseg=1), white, rear @ T(u, v, -.0040))
    boolean(body, cut.obj('_cut', at=(0, 0, h)))

    d = Shape()
    # focus wheel, showing through the slot
    d.add(_arc_band(.0360, .0428, L - .0134, L - .0036, 48.2), grille, back)
    for i in range(62):
        a = -47.4 + 94.8 * i / 61
        d.add(slab(.0009, .0094, .0009, .0002, .0002, cseg=1, eseg=1), grille, R(a, 'Y') @ T(0, BODY_BACK - L + .0085, .0426))
    # front grille: level ridges with a row of small holes under each
    face = back @ T(0, 0, L - .0016)
    R0, R1 = .0215, .0392
    d.add(_hoop([(.0200, -.0004), (r - lip - .0001, -.0004), (r - lip - .0001, .0001), (.0200, .0001)], 72), slot, face)
    d.add(_hoop([(R1, 0), (r - lip - .0002, 0), (r - lip - .0002, .0011), (r - lip - .0005, .0013), (R1 + .0002, .0013), (R1, .0011)], 80), grille, face)
    d.add(_hoop([(.0196, 0), (R0 + .0006, 0), (R0 + .0006, .0011), (R0 + .0002, .0014), (.0200, .0014), (.0196, .0011)], 64), grille, face)
    pitch, rows = .0037, 21
    for k in range(rows + 1):
        y = (k - rows / 2) * pitch
        if abs(y) > R1 - .0010:
            continue
        x1 = math.sqrt(R1 ** 2 - y ** 2) + .0004
        x0 = math.sqrt(R0 ** 2 - y ** 2) if abs(y) < R0 else 0
        for m, n in (((x1 + x0) / 2, x1 - x0), (-(x1 + x0) / 2, x1 - x0)) if x0 else ((0, 2 * x1),):
            d.add(slab(n, .0013, .0012, .0002, .0003, 0, cseg=1, eseg=1), grille, face @ T(m, y, 0))
    for k in range(rows):
        y = (k + .5 - rows / 2) * pitch + .0004
        for i in range(-14, 15):
            x = (i + .25 * (-1) ** k) * .0030
            if R0 + .0018 < math.hypot(x, y) < R1 - .0012:
                d.add(cyl(.00098, .00006, 0, 10), hole, face @ T(x, y, .0002))
    # lens: a dark funnel with the glass sitting well inside
    d.add(lathe([(0, -.0200), (.0206, -.0200), (.0206, .0004), (.0197, .0010), (.0186, .0004), (.0180, -.0010), (.0177, -.0030),
                 (.0166, -.0088), (.0166, -.0130), (0, -.0130)], 64), mat('Lens barrel', '#101215', .3), face)
    d.add(_hoop([(.0156, -.0130), (.0166, -.0130), (.0166, -.0086), (.0160, -.0082), (.0155, -.0088)], 56), mat('Lens ring', '#3a424a', .25, .7), face)
    glass = [(.0158 * math.cos(a), -.0106 + .0072 * math.sin(a)) for a in (i / 9 * TAU / 4 for i in range(10))]
    d.add(lathe([(.0158, -.0130)] + glass, 64), mat('Lens', '#0e282d', .03, coat=1), face)

    # back: from behind, sockets along the top, power on the right
    at = rear @ T(0, 0, -.0008)
    dark, grey = _dark(), _mid()
    for u, v, tall in vents:
        d.add(slab(.0022, tall, .0010, .0002, 0, cseg=1, eseg=1), hole, rear @ T(u, v, -.0036))
    d.add(slab(.0175, .0275, .0008, .0012, .0003), dark, at @ T(.0315, .0010, 0))
    d.add(slab(.0100, .0170, .0010, .0030, .0002), hole, at @ T(.0315, .0010, 0))
    d.add(slab(.0140, .0062, .0003, .0004, .0001, cseg=2), grey, at @ T(.0160, .0318, 0))                       # USB
    d.add(slab(.0126, .0048, .0005, .0002, .0001, cseg=1), hole, at @ T(.0160, .0318, 0))
    d.add(slab(.0116, .0017, .0007, .0001, .0001, cseg=1), dark, at @ T(.0160, .0326, 0))
    d.add(slab(.0152, .0060, .0003, .0010, .0001, cseg=2), grey, at @ T(-.0130, .0308, 0))                      # HDMI
    d.add(slab(.0140, .0048, .0005, .0010, .0001, cseg=2), hole, at @ T(-.0130, .0308, 0))
    d.add(slab(.0100, .0012, .0007, .0001, .0001, cseg=1), dark, at @ T(-.0130, .0310, 0))
    d.add(ring(.0025, .0004, 28, 6), grey, at @ T(.0030, .0300, .0001))                                         # headphones
    d.add(cyl(.0024, .0003, 0, 24), hole, at @ T(.0030, .0300, 0))
    d.add(cyl(.0041, .0014, .0005, 36), dark, at @ T(-.0260, .0285, 0))                                         # power button
    d.add(slab(.0032, .0052, .0003, .0015, 0, cseg=4, eseg=1), hole, at @ T(.0270, .0215, 0) @ R(8, 'Z'))
    d.add(cyl(.0007, .0003, 0, 12), hole, at @ T(-.0100, .0255, 0))
    d.add(cyl(.0016, .0003, .0001, 16), grey, at @ T(-.0015, .0385, 0))
    d.add(cyl(.0008, .0004, .0001, 14), mat('Status light', '#ff3b30', .4, emit=1.4), at @ T(.0164, .0262, 0))
    d.obj('Projector_Details', body)
    empty('Projector_Lens', body, (0, BODY_BACK - L, 0), .02)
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


def _bez(a, b, c, d, n):
    """Points along a curve, without its last one."""
    out = []
    for i in range(n):
        t = i / n
        u = 1 - t
        out.append(tuple(u**3 * a[k] + 3 * u * u * t * b[k] + 3 * u * t * t * c[k] + t**3 * d[k] for k in (0, 1)))
    return out


def _four_ways(xw, xc, yc, xs, yt, yw, mid=.45):
    """A rounded shape, the same left and right, front and back. xw, yw: half sizes at the middle of each side; xc, yt: at the
    corners; yc, xs: where the corner starts and ends."""
    k = .56
    q = (_bez((xw, 0), (xw, yc * mid), (xc, yc * (1 - mid)), (xc, yc), 9)
         + _bez((xc, yc), (xc, yc + (yt - yc) * k), (xs + (xc - xs) * k, yt), (xs, yt), 10)
         + _bez((xs, yt), (xs * (1 - mid * .55), yt), (xs * mid, yw), (0, yw), 14))
    back = [(-x, y) for x, y in reversed(q[1:])]
    half = q + [(0, yw)] + back                       # from the right side round to just before the left side
    return half + [(-x, -y) for x, y in half]


def _stroke(x0, x1, y0, y1, r, w, z, seg=7):
    """A thin line round a rounded rectangle, lying flat."""
    cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
    ring = lambda g, z: [(cx + x, cy + y, z) for x, y in _rrect(x1 - x0 + g, y1 - y0 + g, r + g / 2, seg)]
    rings = [ring(-w, z - .0004), ring(-w, z), ring(w, z), ring(w, z - .0004)]
    return _loft(rings + [rings[0]], False, False)


def make_balance_board():
    """Wii Balance Board, shape measured from a product picture; no logos. The edge with the power button (+Y) faces away
    from the picture."""
    c = begin('BalanceBoard')
    h, lip = .0528, .0120                             # top, and the lower edge of the white shell
    rim = _four_ways(.2232, .2270, .1040, .1970, .1340, .1336)       # the flat top
    out = _four_ways(.2360, .2555, .1180, .2160, .1580, .1362)       # the widest part: pinched in at the middle of each side
    white = mat('Board white', '#eef0f1', .42)

    def ring(q, z, inset=0.):
        r = []
        for (a, b), (x, y) in zip(rim, out):
            x, y = a + (x - a) * q, b + (y - b) * q
            m = math.hypot(x, y)
            r.append((x * (1 - inset / m), y * (1 - inset / m), z))
        return r

    s = Shape()
    side = [(q, lip + .0040 + (h - .0008 - lip - .0040) * (1 - q ** 1.6) ** .56) for q in (1, .985, .95, .89, .80, .69, .56, .42, .28, .15, .05)]
    s.add(_loft([ring(1, lip, .0010), ring(1, lip + .0010)] + [ring(q, z) for q, z in side]
                + [ring(0, h - .0003), ring(0, h, .0008)]), white)
    s.add(_loft([ring(1, .0075, .0110), ring(1, lip + .0010, .0110)]), _mid())
    line, seam, edge = mat('Board line', '#a9b1b8', .6), mat('Board seam', '#4a525a', .7), mat('Board edge line', '#c3c9ce', .6)
    rings = [ring(0, z, i) for i, z in ((-.0002, h - .0006), (.0002, h + .0002), (.0016, h + .0002), (.0020, h - .0004))]
    s.add(_loft(rings + [rings[0]], False, False), edge)
    for x in (-1, 1):
        a, b = sorted((x * .0689, x * .2031))
        s.add(_stroke(a, b, -.1193, .1193, .0220, .0011, h + .0003), line)
    s.add(slab(.4464, .0011, .0006, .0003, .0001, .0001, 1, 1), line, T(0, 0, h - .0003))
    s.add(slab(.0017, .2672, .0008, .0003, .0001, .0001, 1, 1), seam, T(0, 0, h - .0004))
    for y in (-1, 1):                                 # the seam carries on down both long edges
        s.add(slab(.0017, .0010, .0388, .0003, .0001, .0001, 1, 1), seam, T(0, y * .1360, lip + .0010))
    s.add(slab(.0390, .0090, .0085, .0025, .0010, .0010, 4, 2), _pale(), T(0, .1330, .0068))       # power button
    s.add(slab(.0034, .0012, .0034, .0005, .0002, .0002, 2, 1), mat('Controller light', '#5aa9e6', .3, emit=1.5), T(.0125, .1373, .0094))
    board = s.obj('BalanceBoard')
    f = Shape()
    for x in (-1, 1):
        for y in (-1, 1):
            pts = [(a, b) for a, b in ((p[0], p[1]) for p in ring(1, 0, .0022)) if a * x > .168 and b * y > .070]
            pts.sort(key=lambda p: math.atan2(p[1] - y * .100, p[0] - x * .190))
            if x < 0:                                 # keep the points in order across the +-180 degree line
                pts.sort(key=lambda p: math.atan2(p[1] - y * .100, p[0] - x * .190) % TAU)
            cx, cy = sum(p[0] for p in pts) / len(pts), sum(p[1] for p in pts) / len(pts)
            small = lambda k, z: [(cx + (a - cx) * k, cy + (b - cy) * k, z) for a, b in pts]
            f.add(_loft([small(.95, 0), small(.985, .0012), small(1, .0040), small(1, lip + .0008)]), _mid())
    f.obj('BalanceBoard_Feet', board)
    empty('BalanceBoard_LeftFoot', board, (.1360, 0, h), .05)      # as the person sees it, facing -Y
    empty('BalanceBoard_RightFoot', board, (-.1360, 0, h), .05)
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
