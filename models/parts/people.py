"""Two robot characters, matching the drawings on our website.

Each is a set of separate parts joined at the shoulders, elbows, wrists, hips,
knees, ankles and neck. Turn a part to pose it, or use reach() and step() to
put a hand or a foot at a point in the room.
"""
import math
import bpy
from mathutils import Matrix, Vector
from .core import *   # noqa: F401,F403

# main body measures, in metres
HIP = .59                       # hip joint above the floor when standing
THIGH, SHIN = .26, .26          # hip to knee, knee to ankle
UPPER, FORE = .205, .190        # shoulder to elbow, elbow to wrist
ANKLE = .07
TW, TD, TH = .44, .30, .42      # body
HW, HD, HH = .245, .205, .305   # head: half width, half depth, height
HEAD = 1.13                     # head size, 1 = the measures above
GRIP = .0425                    # palm middle to the middle of a held remote


def _head_r(z):
    """Head outline: 1 at the widest, 0 at the crown."""
    b = .035
    if z < b:
        return 1 - .16 * (1 - math.sqrt(max(0, 1 - ((b - z) / b) ** 2)))
    t = (z - b) / (HH - b)
    return max(0, 1 - t ** 2.45) ** (1 / 1.95)


def face(x, z, lift=0.):
    """The point on the front of the head at (x, z)."""
    r = _head_r(max(0, min(z, HH)))
    return -HD * math.sqrt(max(0, r * r - (x / HW) ** 2)) - lift


def _head_shell(k=1., lift=0., seg=56):
    zs = [.0, .003, .010, .020, .035] + [.035 + (HH - .035) * math.sin(TAU / 4 * i / 16) ** .92 for i in range(1, 17)]
    prof = [(_head_r(z) * k if z < HH else 0, z * k + lift) for z in zs]
    return lathe([(0, lift)] + prof, seg, HW, HD)


def _clip(part, keep):
    """Slice a closed shape with a plane (point, normal); keep the normal's side."""
    import bmesh
    me = bpy.data.meshes.new('_c')
    me.from_pydata([tuple(p) for p in part[0]], [], part[1])
    bm = bmesh.new()
    bm.from_mesh(me)
    g = bm.verts[:] + bm.edges[:] + bm.faces[:]
    r = bmesh.ops.bisect_plane(bm, geom=g, plane_co=keep[0], plane_no=keep[1], clear_inner=True)
    edges = [e for e in r['geom_cut'] if isinstance(e, bmesh.types.BMEdge)]
    bmesh.ops.holes_fill(bm, edges=edges, sides=0)
    bm.verts.index_update()
    out = [tuple(v.co) for v in bm.verts], [tuple(v.index for v in f.verts) for f in bm.faces]
    bm.free()
    bpy.data.meshes.remove(me)
    return out


def _head_base(s, green, rim, eye_x=.091, eye_z=.143):
    s.add(_head_shell(), green)
    ink = mat('Ink', 'ink', .35)
    for q in (-1, 1):
        x = q * eye_x
        yaw = R(q * 17, 'Z')
        at = T(x, face(x, eye_z) - .004, eye_z) @ yaw @ R(-6, 'X')
        s.add(ball(.066, .010, .066, 32, 10), mat('Glasses lens', 'green_light', .18), at)
        s.add(ring(.0690, .0085, 40, 10), rim, at @ T(0, -.004, 0) @ R(90, 'X'))
        s.add(ball(.0195, .0075, .0205, 20, 12), ink, at @ T(-q * .006, -.0085, -.004))
        s.add(ball(.0062, .0030, .0062, 12, 8), mat('Eye light', '#ffffff', .3), at @ T(-q * .006 + .006, -.0150, .004))
        cx, cz = q * .172, .060
        s.add(ball(.021, .008, .021, 20, 8), mat('Cheek', 'pink', .7),
              T(cx, face(cx, cz) + .0035, cz) @ R(q * 50, 'Z'))
        # arms of the glasses, back along the head
        pts = []
        for t in range(6):
            a = math.radians(34 + t * 11)
            rr = _head_r(eye_z + .01)
            pts.append((q * (HW * rr * math.sin(a) + .006), -HD * rr * math.cos(a) - .004, eye_z + .012))
        s.add(tube([(x + q * .062, face(x, eye_z) + .022, eye_z + .012)] + pts[1:], .0050, 8), rim)
    y = face(0, eye_z)
    s.add(tube(smooth_path([(-.030, y + .000, eye_z + .012), (0, y - .007, eye_z + .020), (.030, y + .000, eye_z + .012)], 5), .0072, 10), rim)


def _smile(s, z=.052, w=.030, d=.013):
    pts = []
    for i in range(11):
        x = -w + 2 * w * i / 10
        zz = z - d * (1 - (x / w) ** 2)
        pts.append((x, face(x, zz) - .001, zz))
    s.add(tube(pts, .0046, 8), mat('Ink', 'ink', .35))


def _knitter_head(s):
    green = mat('Robot green', 'green', .42)
    _head_base(s, green, mat('Plum rim', 'plum', .3))
    _smile(s)
    hair, line = mat('Grey hair', '#c3c9d0', .75), mat('Hair line', '#a3acb6', .75)
    s.add(_clip(_head_shell(1.045, -.002), ((0, -.10, .247), (0, .62, .78))), hair)
    # combed lines
    for q in (-1, 1):
        for a0, a1, t0 in ((.10, .52, .985), (.16, .62, .93)):
            pts = []
            for i in range(8):
                x = q * HW * (a0 + (a1 - a0) * i / 7)
                z = HH * t0 - .20 * (x ** 2) / HW
                r = _head_r(z / 1.045)
                pts.append((x, -HD * 1.045 * math.sqrt(max(0, r * r - (x / HW / 1.045) ** 2)) - .0005, z))
            s.add(tube(pts, .0032, 6), line)
    bun = T(0, .035, HH + .052)
    s.add(ball(.070, .068, .062, 28, 16), hair, bun)
    for k, tilt in ((-.022, 12), (.004, 4), (.030, -8)):
        rr = math.sqrt(1 - (k / .062) ** 2) * .069
        s.add(ring(rr, .0034, 32, 6), line, bun @ T(0, 0, k) @ R(tilt, 'X') @ R(tilt * .6, 'Y'))
    gold, plum = mat('Needle', 'gold', .35), mat('Needle end', 'plum', .4)
    for q in (-1, 1):
        a, b = Vector((-q * .065, .035 + q * .010, HH + .018)), Vector((q * .128, .035 + q * .010, HH + .158))
        s.add(rod(a, b, .0062, None, 10), gold)
        s.add(ball(.0185, seg=18, rings=12), plum, T(*b))
    # gold bead chain on the glasses, looping back behind the cheeks
    for q in (-1, 1):
        line = []
        for i in range(201):
            t = i / 200
            a = math.radians(52 + 44 * t)
            z = .150 - .100 * math.sin(math.pi * t) ** .8
            rr = _head_r(z) * 1.02
            line.append(Vector((q * (HW * rr * math.sin(a) + .003), -(HD * rr * math.cos(a)) - .003, z)))
        far = [0]
        for u, w in zip(line, line[1:]):
            far.append(far[-1] + (w - u).length)
        for i in range(22):                       # beads at even steps along the chain
            k = min(range(201), key=lambda j: abs(far[j] - far[-1] * i / 21))
            s.add(ball(.0052, seg=8, rings=6), gold, T(*line[k]))


def _whittler_head(s):
    green = mat('Robot green', 'green', .42)
    ink = mat('Ink', 'ink', .35)
    _head_base(s, green, ink, eye_z=.134)
    cap, brim, line = mat('Cap', 'cap', .9), mat('Cap brim', 'cap_dark', .9), mat('Cap line', 'cap_line', .9)
    cx, cy, cz = HW * 1.04, HD * 1.07, .110          # soft flat cap, a little fuller at the front
    on = T(0, -.004, .226) @ R(5, 'X')
    s.add(ball(cx, cy, cz, 48, 20, -.016), cap, on)
    s.add(ball(.185, .165, .0105, 40, 10), brim, T(0, -.140, .220) @ R(9, 'X'), lambda p: Vector((p.x, p.y, p.z - .55 * p.x ** 2)))
    s.add(ball(.016, .016, .008, 16, 8), brim, on @ T(0, 0, cz))
    for i in range(8):
        a = TAU * (i + .5) / 8
        pts = [on @ Vector((cx * math.cos(e) * math.sin(a), -cy * math.cos(e) * math.cos(a), cz * math.sin(e)))
               for e in (math.radians(82 - 9 * j) for j in range(8))]
        s.add(tube(pts, .0026, 6), line)
    for q in (-1, 1):
        s.add(rod((q * .112, .01, .285), (q * .165, .01, .418), .0105, None, 14), green)
    # moustache: two soft tapering tufts, curved round the face
    for q in (-1, 1):
        path = smooth_path([(0, 0, .070), (.026, 0, .073), (.052, 0, .062), (.078, 0, .056), (.100, 0, .066), (.110, 0, .082)], 5)
        pts = [(q * p.x, face(p.x, p.z) - .006, p.z) for p in path]
        n = len(pts) - 1
        rad = [(.0135 + .0115 * math.sin(math.pi * min(1, i / n * 1.7) ** .9) if i / n < .55 else .0172 * ((1 - i / n) / .45) ** .8 + .0022) for i in range(n + 1)]
        s.add(tube(pts, rad, 14), mat('Moustache', '#fdfcf8', .75))


# ------------------------------------------------------------ bodies
def _knitter_body(parent):
    green, plum, dark = mat('Robot green', 'green', .42), mat('Cardigan', 'plum', .9), mat('Cardigan dark', 'plum_dark', .9)
    s = Shape()
    t = .013
    s.add(slab(TW + 2 * t, TD + 2 * t, TH + .012, .11, .050, .050, 9, 5), plum, T(0, 0, -.006))
    coat = s.obj('Knitter_Body', parent)
    # cut the V neck and the front opening
    k = Shape()
    v = [(-.092, TH + .05), (-.092, TH + .004), (-.0085, .235), (-.0085, -.05), (.0085, -.05), (.0085, .235), (.092, TH + .004), (.092, TH + .05)]
    k.add(plate(v, .20), dark, T(0, -.055, 0))
    boolean(coat, k.obj('_v'))
    s = Shape()
    s.add(slab(TW, TD, TH, .10, .045, .045, 9, 5), green)
    y = -TD / 2 - t
    # knitted cables, buttons, pocket with a small remote peeping out
    for q in (-1, 1):
        for off in (0, math.pi):
            pts = [(q * .150 + .0085 * math.sin(i / 40 * TAU * 4 + off), _bodyy(q * .150, t) - .001, .055 + .30 * i / 40) for i in range(41)]
            s.add(tube(pts, .0042, 5), dark)
        s.add(tube([(q * (.0165 + (.092 - .0085) * u), _bodyy(0, t) - .0005 + (0 if u < .93 else .006), (.235 if j else .03) + (TH - .235) * u)
                    for j, u in [(0, 0)] + [(1, .1 * i) for i in range(10)]], .0068, 8), dark)
    for z, col in ((.200, 'gold'), (.142, 'teal'), (.084, 'cream')):
        s.add(cyl(.0125, .006, .0025, 24), mat('Button ' + col, col, .4), T(-.036, y + .001, z) @ FRONT)
        for q in (-1, 1):
            s.add(cyl(.0018, .0066, 0, 8), mat('Ink', 'ink', .35), T(-.036 + q * .004, y + .001, z) @ FRONT)
    px = .092
    s.add(slab(.028, .010, .075, .004, .003, cseg=3), mat('Pocket remote', '#2d3947', .4), T(px, y - .003, .085))
    s.add(cyl(.0050, .0012, 0, 16), mat('Remote light', '#ff6a55', .4), T(px, y - .0075, .145) @ FRONT)
    s.add(slab(.078, .070, .012, .016, .005, .001, 5, 3), dark, T(px, y + .003, .080) @ FRONT)
    # ribbed hem
    s.add(slab(TW + 2 * t + .008, TD + 2 * t + .008, .034, .114, .010, .010, 9, 2), dark, T(0, 0, .018))
    s.add(cyl(.060, .05, .004, 28), mat('Neck', 'green_dark', .5), T(0, 0, TH - .012))
    s.obj('Knitter_BodyDetails', coat)
    return coat


def _bodyy(x, t, r=.10):
    """Front surface of the rounded body at x."""
    hx, hy, rr = TW / 2 + t, TD / 2 + t, r + (.01 if t else 0)
    d = abs(x) - (hx - rr)
    return -(hy - rr + math.sqrt(max(0, rr * rr - d * d))) if d > 0 else -hy


def _whittler_body(parent):
    shirt, trousers, red = mat('Shirt', 'cream', .85), mat('Trousers', 'slate', .85), mat('Braces', 'red', .7)
    ink, teal = mat('Ink', 'ink', .35), mat('Bow tie', 'teal', .75)
    s = Shape()
    s.add(slab(TW, TD, TH, .10, .045, .045, 9, 5), shirt)
    t = .009
    s.add(slab(TW + 2 * t, TD + 2 * t, .158, .108, .010, .045, 9, 4), trousers, T(0, 0, -.006))
    for q in (-1, 1):
        x = q * .115
        hy = TD / 2 + .0035
        path = [(x, _bodyy(x, 0) - .0145, .135), (x, _bodyy(x, 0) - .0040, .175)]
        path += [(x, _bodyy(x, 0) - .0035, TH - .06)]
        path += [(x, _bodyy(x, 0) - .0035 + .046 * (1 - math.cos(a)), TH - .0445 + .048 * math.sin(a)) for a in (i / 5 * TAU / 4 for i in range(6))]
        path += [(x, -_bodyy(x, 0) + .0035 - .046 * (1 - math.sin(a)), TH - .0445 + .048 * math.cos(a)) for a in (i / 5 * TAU / 4 for i in range(6))]
        path += [(x, -_bodyy(x, 0) + .0040, .175), (x, -_bodyy(x, 0) + .0145, .135)]
        s.add(tube(path, 1, up=(1, 0, 0), flat=(.006, .030)), red)
        for g in (-1, 1):
            s.add(cyl(.0125, .006, .0025, 24), mat('Brass button', 'gold', .35), T(x, g * (-_bodyy(x, 0) + .0150), .135) @ R(-90 * g, 'X'))
    y = -TD / 2
    for q in (-1, 1):
        s.add(plate([(q * .004, -.010), (q * .062, -.034), (q * .066, 0), (q * .062, .034), (q * .004, .010)][::q], .020, .007), teal, T(0, y + .002, TH - .052))
    s.add(ball(.0145, .012, .0165, 16, 10), teal, T(0, y - .013, TH - .052))
    for z in (.300, .240, .190):
        s.add(cyl(.0062, .0035, .0012, 16), ink, T(0, y, z) @ FRONT)
    s.add(cyl(.060, .05, .004, 28), mat('Neck', 'green_dark', .5), T(0, 0, TH - .012))
    return s.obj('Whittler_Body', parent)


# ------------------------------------------------------------ hands and feet
def _hand_mesh(name, kind, side):
    """'grip' curls round something held along the hand's front (-Y), buttons up;
    'open' is a relaxed mitten with the fingers pointing down (-Z)."""
    s = Shape()
    g = mat('Robot green', 'green', .42)
    q = side                                      # +1 left hand, -1 right hand
    if kind == 'grip':
        s.add(ball(.040, .050, .034, 24, 14), g, T(0, 0, .002))
        for i, y in enumerate((-.027, -.005, .017)):
            pts = smooth_path([(-q * .020, y, .010), (-q * .0335, y, .024), (-q * .0345, y, .044), (-q * .0250, y - .001, .0605), (-q * .0130, y - .002, .0655)], 4)
            s.add(tube(pts, .0112, 10), g)
        pts = smooth_path([(q * .022, .020, .010), (q * .0345, .010, .028), (q * .0325, -.006, .050), (q * .017, -.021, .0655), (q * .003, -.030, .0680)], 4)
        s.add(tube(pts, .0122, 10), g)
    else:
        s.add(ball(.027, .042, .046, 24, 14), g, T(0, 0, -.012))
        for i, y in enumerate((-.026, 0, .025)):
            L = (.092, .100, .088)[i]
            s.add(tube(smooth_path([(0, y * .9, -.03), (q * .001, y * 1.08, -.062), (-q * .008, y * 1.10, -L)], 4), .0128, 10), g)
        s.add(tube(smooth_path([(0, -.022, .000), (-q * .006, -.047, -.018), (-q * .010, -.056, -.044)], 4), .0125, 10), g)
    return s.mesh(name)


def _foot(s, kind):
    sole = -ANKLE
    if kind == 'slipper':
        m, w = mat('Slipper', 'pink', .9), mat('Slipper trim', '#ffffff', .95)
        base = mat('Slipper sole', '#d98792', .9)
        s.add(ball(.062, .118, .060, 28, 16, -.036), m, T(0, -.045, sole + .046))
        s.add(ball(.052, .058, .062, 24, 14, -.040), m, T(0, .015, sole + .050))
        s.add(ring(.047, .0125, 28, 10), w, T(0, .012, sole + .096))
        s.add(slab(.112, .222, .012, .054, .004, .003, 9, 2), base, T(0, -.045, sole))
        for i in range(12):                       # fluffy pom-pom
            z = 1 - 2 * (i + .5) / 12
            a = i * 2.4
            r = math.sqrt(1 - z * z)
            s.add(ball(.0130, seg=7, rings=5), w, T(.0125 * r * math.cos(a), -.108 + .0125 * r * math.sin(a), sole + .098 + .0125 * z))
    else:
        m, d = mat('Shoe leather', 'wood', .45), mat('Shoe sole', '#5d4426', .7)
        s.add(ball(.058, .120, .056, 28, 16, -.032), m, T(0, -.050, sole + .044))
        s.add(ball(.056, .064, .074, 24, 14, -.038), m, T(0, .012, sole + .050))
        s.add(slab(.112, .232, .014, .054, .003, .002, 9, 2), d, T(0, -.047, sole))
        for y, z in ((-.062, .096), (-.080, .091)):
            s.add(tube(smooth_path([(-.022, y, z - .006), (0, y - .002, z + .0015), (.022, y, z - .006)], 4), .0035, 6), mat('Lace', 'cream', .8), T(0, 0, sole))


# ------------------------------------------------------------ whole characters
def _character(name, look):
    c = begin(name)
    root = empty(name, None, (0, 0, 0), .15)
    hips = empty(name + '_Hips', root, (0, 0, HIP), .10)
    green = mat('Robot green', 'green', .42)
    body = (_knitter_body if look == 'knitter' else _whittler_body)(hips)
    body.location = (0, 0, -.042)
    s = Shape()
    (_knitter_head if look == 'knitter' else _whittler_head)(s)
    s.v = [(x * HEAD, y * HEAD, z * HEAD) for x, y, z in s.v]
    s.obj(name + '_Head', body, (0, 0, TH + .003))
    sleeve = mat('Cardigan', 'plum', .9) if look == 'knitter' else mat('Shirt', 'cream', .85)
    cuff = mat('Cardigan dark', 'plum_dark', .9) if look == 'knitter' else mat('Shirt cuff', '#ece0c4', .85)
    leg = green if look == 'knitter' else mat('Trousers', 'slate', .85)
    for q, tag in ((1, 'L'), (-1, 'R')):          # the character's own left is +X
        s = Shape()
        s.add(rod((0, 0, 0), (0, 0, -UPPER), .057, .050, 24), sleeve)
        up = s.obj(f'{name}_UpperArm_{tag}', body, (q * (TW / 2 + .028), 0, TH - .075))
        up['length'], up['bend'] = UPPER, -1
        s = Shape()
        end = -.135 if look == 'knitter' else -.060
        s.add(rod((0, 0, 0), (0, 0, end), .050, .047, 24), sleeve)
        s.add(ring(.0445, .0095, 28, 8), cuff, T(0, 0, end - .034))
        s.add(rod((0, 0, -.05), (0, 0, -FORE), .036, .032, 20), green)
        low = s.obj(f'{name}_LowerArm_{tag}', up, (0, 0, -UPPER))
        low['length'] = FORE
        for kind in ('grip', 'open'):
            _hand_mesh(f'{name}_Hand_{tag}_{kind}', kind, q).use_fake_user = True
        hand = link(bpy.data.objects.new(f'{name}_Hand_{tag}', bpy.data.meshes[f'{name}_Hand_{tag}_open']), low, (0, 0, -FORE))
        empty(f'{name}_Hold_{tag}', hand, (0, 0, GRIP), .04)
        s = Shape()
        s.add(rod((0, 0, 0), (0, 0, -THIGH), .066, .058, 24), leg)
        th = s.obj(f'{name}_UpperLeg_{tag}', hips, (q * .105, 0, 0))
        th['length'], th['bend'] = THIGH, 1
        s = Shape()
        s.add(rod((0, 0, 0), (0, 0, -SHIN + (.012 if look == 'knitter' else .030)), .058, .044 if look == 'knitter' else .045, 24), leg)
        sh = s.obj(f'{name}_LowerLeg_{tag}', th, (0, 0, -THIGH))
        sh['length'] = SHIN
        s = Shape()
        _foot(s, 'slipper' if look == 'knitter' else 'shoe')
        ft = s.obj(f'{name}_Foot_{tag}', sh, (0, 0, -SHIN))
        ft.rotation_euler.z = math.radians(q * 8)
    # easy standing pose
    for q, tag in ((1, 'L'), (-1, 'R')):
        c.objects[f'{name}_UpperArm_{tag}'].rotation_euler = (math.radians(4), math.radians(-q * 9), 0)
        c.objects[f'{name}_LowerArm_{tag}'].rotation_euler = (math.radians(-14), math.radians(q * 3), 0)
    return c


def make_knitter():
    """Grey bun with knitting needles, plum cardigan, pink slippers."""
    return _character('Knitter', 'knitter')


def make_whittler():
    """Flat cap, white moustache, bow tie and red braces."""
    return _character('Whittler', 'whittler')


# ------------------------------------------------------------ posing
def set_hand(coll, who, side, kind):
    """kind: 'grip' or 'open'."""
    part(coll, f'{who}_Hand_{side}').data = bpy.data.meshes[f'{who}_Hand_{side}_{kind}']


def _limb(upper, lower, target, pole):
    """Bend a two-part limb so that its end lands on target (room position)."""
    w = world(upper)
    a, target = w.translation, Vector(target)
    L1, L2 = upper['length'], lower['length']
    d = target - a
    dist = max(min(d.length, (L1 + L2) * .9995), abs(L1 - L2) * 1.001 + 1e-4)
    d.normalize()
    pole = Vector(pole)
    side = (pole - d * pole.dot(d)).normalized()
    ca = (L1 * L1 + dist * dist - L2 * L2) / (2 * L1 * dist)
    sa = math.sqrt(max(0, 1 - ca * ca))
    knee = a + d * ca * L1 + side * sa * L1
    end = a + d * dist
    bend = upper['bend']
    for o, p, q in ((upper, a, knee), (lower, knee, end)):
        z = (p - q).normalized()
        y = side * -bend                          # elbows bend forwards, knees back
        y = (y - z * y.dot(z)).normalized()
        x = y.cross(z).normalized()
        set_world(o, Matrix.Translation(p) @ Matrix((x, y, z)).transposed().to_4x4())
    return end


def reach(coll, who, side, target, pole=(0, 0, -1), hand=None):
    """Put a hand at target. pole is the way the elbow points.
    hand is an optional (forward, up) pair that turns the hand."""
    lower = part(coll, f'{who}_LowerArm_{side}')
    got = _limb(part(coll, f'{who}_UpperArm_{side}'), lower, target, pole)
    h = part(coll, f'{who}_Hand_{side}')
    if hand:
        set_world(h, look_matrix(got, *hand))
    return got


def hold(coll, who, side, item, forward, up=(0, 0, 1), shift=(0, 0, 0)):
    """Put an item (a Wii Remote, a Nunchuk) in a hand that is already in place."""
    set_hand(coll, who, side, 'grip')
    h = part(coll, f'{who}_Hand_{side}')
    set_world(h, look_matrix(world(h).translation, forward, up))
    grip = part(coll, f'{who}_Hold_{side}')
    item.parent = grip
    item.matrix_basis = T(*shift)


def step(coll, who, side, sole, facing, pole=None):
    """Put a foot flat, with its sole at a point and its toes pointing along facing."""
    f = Vector(facing).normalized()
    ankle = Vector(sole) + Vector((0, 0, ANKLE))
    got = _limb(part(coll, f'{who}_UpperLeg_{side}'), part(coll, f'{who}_LowerLeg_{side}'), ankle, pole or f)
    set_world(part(coll, f'{who}_Foot_{side}'), look_matrix(got, f))
