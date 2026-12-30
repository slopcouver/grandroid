"""Shared tools: colours, materials, simple shapes and object helpers.

Everything is in real metres, Z up. Items face the front view (-Y).
Shapes are plain (vertices, faces) lists, collected in a Shape and turned
into one tidy object with rounded, evenly shaded edges.
"""
import math
import bpy
import bmesh
from mathutils import Matrix, Vector

TAU = math.tau

# ---------------------------------------------------------------- colours
PALETTE = dict(
    ink='#1c2530', green='#94bf62', green_dark='#76a146', green_light='#cfe3ba',
    plum='#8e2f4f', plum_dark='#6f2039', gold='#efb93c', gold_dark='#d9a02a',
    cream='#fff6e2', grey='#d9dde2', grey_dark='#b4bcc6', pink='#f3a3ad',
    blue='#0b3d91', wood='#b98a4e', wood_dark='#94692f', teal='#2f7f7a',
    slate='#5b6b7c', red='#c8443a', cap='#8a7a63', cap_dark='#6d5e4a',
    cap_line='#a5947b', wall='#cfe5dc', rug='#c4576b', white='#fbfbf9',
)


def lin(hexcol):
    """'#rrggbb' to linear RGBA, which is what Blender materials want."""
    h = PALETTE.get(hexcol, hexcol).lstrip('#')
    out = []
    for i in (0, 2, 4):
        c = int(h[i:i + 2], 16) / 255
        out.append(c / 12.92 if c <= .04045 else ((c + .055) / 1.055) ** 2.4)
    return (*out, 1.0)


def mat(name, color='#ffffff', rough=.5, metal=0., emit=0., alpha=1., coat=0.):
    """A plain PBR material. Asking twice for the same name returns the same one."""
    m = bpy.data.materials.get(name)
    if m:
        return m
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    p = m.node_tree.nodes['Principled BSDF']
    c = lin(color)
    p.inputs['Base Color'].default_value = c
    p.inputs['Roughness'].default_value = rough
    p.inputs['Metallic'].default_value = metal
    if coat:
        p.inputs['Coat Weight'].default_value = coat
        p.inputs['Coat Roughness'].default_value = .08
    if emit:
        p.inputs['Emission Color'].default_value = c
        p.inputs['Emission Strength'].default_value = emit
    if alpha < 1:
        p.inputs['Alpha'].default_value = alpha
        m.surface_render_method = 'BLENDED'
    m.diffuse_color = c
    m.roughness = rough
    return m


def image_mat(name, path, rough=.6, emit=0., use_alpha=False):
    """A material that shows a picture. With emit it glows and ignores room light.

    To change the picture later: load a new image into the 'Picture' node.
    """
    m = bpy.data.materials.get(name)
    if m:
        return m
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    nt = m.node_tree
    p = nt.nodes['Principled BSDF']
    t = nt.nodes.new('ShaderNodeTexImage')
    t.name = t.label = 'Picture'
    t.location = (-400, 200)
    t.image = bpy.data.images.load(str(path), check_existing=True)
    p.inputs['Roughness'].default_value = rough
    if emit:
        p.inputs['Base Color'].default_value = (0, 0, 0, 1)
        p.inputs['Specular IOR Level'].default_value = 0
        p.inputs['Emission Strength'].default_value = emit
        nt.links.new(t.outputs['Color'], p.inputs['Emission Color'])
    else:
        nt.links.new(t.outputs['Color'], p.inputs['Base Color'])
    if use_alpha:
        nt.links.new(t.outputs['Alpha'], p.inputs['Alpha'])
        m.surface_render_method = 'BLENDED'
    return m


# ---------------------------------------------------------------- shapes
def _loft(rings, cap0=True, cap1=True):
    n = len(rings[0])
    v = [p for r in rings for p in r]
    f = []
    for i in range(len(rings) - 1):
        for j in range(n):
            k = (j + 1) % n
            f.append((i * n + j, i * n + k, (i + 1) * n + k, (i + 1) * n + j))
    if cap0:
        f.append(tuple(reversed(range(n))))
    if cap1:
        f.append(tuple((len(rings) - 1) * n + j for j in range(n)))
    return v, f


def _rrect(w, d, r, seg):
    """Outline of a rounded rectangle, always the same number of points."""
    r = max(min(r, w / 2 - 1e-6, d / 2 - 1e-6), 1e-6)
    pts = []
    for cx, cy, a0 in ((w / 2 - r, d / 2 - r, 0), (-w / 2 + r, d / 2 - r, 1),
                       (-w / 2 + r, -d / 2 + r, 2), (w / 2 - r, -d / 2 + r, 3)):
        for i in range(seg + 1):
            a = (a0 + i / seg) * TAU / 4
            pts.append((cx + r * math.cos(a), cy + r * math.sin(a)))
    return pts


def slab(w, d, h, r=.01, top=.003, bot=None, cseg=6, eseg=3, scale_top=1.):
    """A rounded box standing on z=0. r rounds the upright corners;
    top and bot round the upper and lower edges."""
    bot = top if bot is None else bot
    rings = []
    prof = []
    for i in range(eseg + 1):
        a = i / eseg * TAU / 4
        prof.append((bot * (1 - math.sin(a)), bot * (1 - math.cos(a))))
    for i in range(eseg + 1):
        a = i / eseg * TAU / 4
        prof.append((top * (1 - math.cos(a)), h - top + top * math.sin(a)))
    for inset, z in prof:
        k = 1 + (scale_top - 1) * z / h
        rings.append([(x * k, y * k, z) for x, y in
                      _rrect(w - 2 * inset, d - 2 * inset, r - inset, cseg)])
    return _loft(rings)


def lathe(profile, seg=48, sx=1., sy=1.):
    """Spin (radius, z) points round the Z axis. Ends are closed."""
    rings = [[(r * sx * math.cos(TAU * j / seg), r * sy * math.sin(TAU * j / seg), z)
              for j in range(seg)] for r, z in ((max(r, 1e-5), z) for r, z in profile)]
    return _loft(rings)


def cyl(r, h, bevel=0., seg=32, r2=None, eseg=2):
    """A cylinder or cone standing on z=0 with softened rims."""
    r2 = r if r2 is None else r2
    p = []
    if bevel:
        p += [(r - bevel * (1 - math.sin(a)), bevel * (1 - math.cos(a)))
              for a in (i / eseg * TAU / 4 for i in range(eseg + 1))]
        p += [(r2 - bevel * (1 - math.cos(a)), h - bevel + bevel * math.sin(a))
              for a in (i / eseg * TAU / 4 for i in range(eseg + 1))]
    else:
        p = [(r, 0), (r2, h)]
    return lathe(p, seg)


def ball(rx=.01, ry=None, rz=None, seg=20, rings=12, zmin=None):
    """An egg shape round the origin. zmin flattens the underside (soles)."""
    ry = rx if ry is None else ry
    rz = rx if rz is None else rz
    v, f = lathe([(math.sin(math.pi * i / rings), -math.cos(math.pi * i / rings))
                  for i in range(rings + 1)], seg)
    v = [(x * rx, y * ry, z * rz) for x, y, z in v]
    if zmin is not None:
        v = [(x, y, max(z, zmin)) for x, y, z in v]
    return v, f


def ring(R, r, seg=36, rseg=10, arc=1., flat=1.):
    """A ring (or part of one) in the XY plane."""
    n = seg + (0 if arc >= 1 else 1)
    rings = []
    for i in range(n):
        a = TAU * arc * i / seg
        rings.append([((R + r * math.cos(b)) * math.cos(a), (R + r * math.cos(b)) * math.sin(a),
                       r * flat * math.sin(b)) for b in (TAU * j / rseg for j in range(rseg))])
    if arc >= 1:
        rings.append(rings[0])
        v, f = _loft(rings, False, False)
        return v, f
    return _loft(rings)


def smooth_path(pts, n=8):
    """A flowing line through the given points (Catmull-Rom)."""
    P = [Vector(p) for p in pts]
    P = [2 * P[0] - P[1]] + P + [2 * P[-1] - P[-2]]
    out = []
    for i in range(1, len(P) - 2):
        a, b, c, d = P[i - 1:i + 3]
        for k in range(n):
            t = k / n
            out.append(.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t
                             + (3 * b - a - 3 * c + d) * t ** 3))
    out.append(P[-2])
    return out


def tube(pts, r, seg=10, round_ends=True, up=None, flat=None):
    """A round rod along points. r may be a number or one radius per point.
    flat=(a, b) gives an a-by-b strap instead."""
    P = [Vector(p) for p in pts]
    R = r if hasattr(r, '__len__') else [r] * len(P)
    T = []
    for i in range(len(P)):
        t = P[min(i + 1, len(P) - 1)] - P[max(i - 1, 0)]
        T.append(t.normalized())
    n = Vector(up) if up else (Vector((0, 0, 1)) if abs(T[0].z) < .9 else Vector((1, 0, 0)))
    frames = []
    for t in T:
        n = (n - t * n.dot(t)).normalized()
        frames.append((n, t.cross(n)))
    P2, R2, F2 = list(P), list(R), list(frames)
    if round_ends and not flat:
        cap = 3 if seg < 20 else 5
        for i in range(1, cap + 1):
            a = i / cap * TAU / 4 * .98
            P2.insert(0, P[0] - T[0] * R[0] * math.sin(a)); R2.insert(0, R[0] * math.cos(a)); F2.insert(0, frames[0])
            P2.append(P[-1] + T[-1] * R[-1] * math.sin(a)); R2.append(R[-1] * math.cos(a)); F2.append(frames[-1])
    rings = []
    for p, rr, (a, b) in zip(P2, R2, F2):
        if flat:
            rings.append([p + b * x + a * y for x, y in _rrect(flat[0], flat[1], min(flat) * .3, 2)])
        else:
            rings.append([p + a * rr * math.cos(TAU * j / seg) + b * rr * math.sin(TAU * j / seg)
                          for j in range(seg)])
    v, f = _loft(rings)
    return [tuple(q) for q in v], f


def rod(a, b, r=.01, r2=None, seg=16):
    """A straight round-ended rod from a to b (a limb, a leg, a needle)."""
    return tube([a, b], [r, r if r2 is None else r2], seg)


def plate(outline, depth, bevel=0.):
    """A flat cut-out (x, z outline) with thickness, front face towards -Y."""
    n = len(outline)
    cx = sum(p[0] for p in outline) / n
    cz = sum(p[1] for p in outline) / n

    def inset(k):
        out = []
        for i, (x, z) in enumerate(outline):
            a, b = outline[i - 1], outline[(i + 1) % n]
            tx, tz = b[0] - a[0], b[1] - a[1]
            L = math.hypot(tx, tz) or 1
            nx, nz = tz / L, -tx / L
            if area < 0:
                nx, nz = -nx, -nz
            out.append((x - nx * k, z - nz * k))
        return out
    area = sum(outline[i][0] * outline[(i + 1) % n][1] - outline[(i + 1) % n][0] * outline[i][1]
               for i in range(n))
    rings = [[(x, 0, z) for x, z in outline]]
    if bevel:
        for a in (0, .5, 1):
            t = a * TAU / 4
            rings.append([(x, -(depth - bevel + bevel * math.sin(t)), z)
                          for x, z in inset(bevel * (1 - math.cos(t)))])
    else:
        rings.append([(x, -depth, z) for x, z in outline])
    return _loft(rings)


# ---------------------------------------------------------------- moving shapes
def T(x=0, y=0, z=0):
    return Matrix.Translation((x, y, z))


def R(deg, axis='X'):
    return Matrix.Rotation(math.radians(deg), 4, axis)


def S(x=1, y=1, z=1):
    return Matrix.Diagonal((x, y, z, 1))


FRONT = R(90, 'X')          # turns something standing on z=0 to stick out towards -Y


class Shape:
    """Collects simple shapes, each with its own material, for one object."""

    def __init__(self):
        self.v, self.f, self.m, self.mats = [], [], [], []

    def add(self, part, material, move=None, warp=None):
        v, f = part
        if move is not None:
            v = [move @ Vector(p) for p in v]
        if warp:
            v = [warp(Vector(p)) for p in v]
        if material not in self.mats:
            self.mats.append(material)
        k, o = self.mats.index(material), len(self.v)
        self.v += [tuple(p) for p in v]
        self.f += [tuple(i + o for i in q) for q in f]
        self.m += [k] * len(f)
        return self

    def mesh(self, name, sharp=38, flip_check=True):
        me = bpy.data.meshes.new(name)
        me.from_pydata(self.v, [], self.f)
        for m in self.mats:
            me.materials.append(m)
        me.polygons.foreach_set('material_index', self.m)
        me.validate()
        bm = bmesh.new()
        bm.from_mesh(me)
        bmesh.ops.remove_doubles(bm, verts=bm.verts, dist=1e-6)
        bmesh.ops.dissolve_degenerate(bm, edges=bm.edges, dist=1e-6)
        if flip_check:
            bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
        bm.to_mesh(me)
        bm.free()
        tidy(me, sharp)
        return me

    def obj(self, name, parent=None, at=(0, 0, 0), sharp=38, coll=None):
        return link(bpy.data.objects.new(name, self.mesh(name, sharp)), parent, at, coll)


def tidy(me, sharp=38):
    """Smooth shading that keeps flat faces looking flat."""
    me.shade_smooth()
    me.set_sharp_from_angle(angle=math.radians(sharp))
    o = bpy.data.objects.new('_tmp', me)
    bpy.context.scene.collection.objects.link(o)
    w = o.modifiers.new('w', 'WEIGHTED_NORMAL')
    w.keep_sharp = True
    w.weight = 60
    dg = bpy.context.evaluated_depsgraph_get()
    dg.update()
    done = bpy.data.meshes.new_from_object(o.evaluated_get(dg), depsgraph=dg)
    bpy.data.objects.remove(o)
    # copy the finished normals back
    normals = [tuple(n.vector) for n in done.corner_normals]
    bpy.data.meshes.remove(done)
    me.normals_split_custom_set(normals)


# ---------------------------------------------------------------- objects
_current = [None]


def begin(name):
    """Start a new item: later objects go into this collection."""
    c = bpy.data.collections.new(name)
    _current[0] = c
    return c


def link(o, parent=None, at=(0, 0, 0), coll=None):
    (coll or _current[0]).objects.link(o)
    o.location = at
    if parent:
        o.parent = parent
    return o


def empty(name, parent=None, at=(0, 0, 0), size=.05, rot=(0, 0, 0)):
    o = bpy.data.objects.new(name, None)
    o.empty_display_size = size
    o.empty_display_type = 'PLAIN_AXES'
    o.rotation_euler = [math.radians(a) for a in rot]
    return link(o, parent, at)


def quad_uv(name, corners, material, parent=None, at=(0, 0, 0)):
    """A flat picture. Corners go: bottom left, bottom right, top right, top left."""
    me = bpy.data.meshes.new(name)
    me.from_pydata(corners, [], [(0, 1, 2, 3)])
    uv = me.uv_layers.new(name='UVMap')
    for i, c in enumerate(((0, 0), (1, 0), (1, 1), (0, 1))):
        uv.data[i].uv = c
    me.materials.append(material)
    return link(bpy.data.objects.new(name, me), parent, at)


def rounded_picture(name, w, d, r, z, material, parent=None):
    """A flat picture with rounded corners, facing up (phone and tablet screens)."""
    pts = _rrect(w, d, max(r, .001), 6)
    me = bpy.data.meshes.new(name)
    me.from_pydata([(x, y, z) for x, y in pts], [], [tuple(range(len(pts)))])
    uv = me.uv_layers.new(name='UVMap')
    for i, (x, y) in enumerate(pts):
        uv.data[i].uv = (x / w + .5, y / d + .5)
    me.materials.append(material)
    return link(bpy.data.objects.new(name, me), parent)


def cord(name, pts, r, material, parent=None, res=6, bevel=3):
    """A bendable cable: a real curve you can edit in Blender."""
    cu = bpy.data.curves.new(name, 'CURVE')
    cu.dimensions = '3D'
    cu.bevel_depth = r
    cu.bevel_resolution = bevel
    cu.resolution_u = res
    cu.use_fill_caps = True
    cu.materials.append(material)
    set_cord(cu, pts)
    return link(bpy.data.objects.new(name, cu), parent)


def set_cord(cu, pts):
    cu.splines.clear()
    s = cu.splines.new('BEZIER')
    s.bezier_points.add(len(pts) - 1)
    P = [Vector(p) for p in pts]
    for i, b in enumerate(s.bezier_points):
        t = (P[min(i + 1, len(P) - 1)] - P[max(i - 1, 0)])
        prev = (P[i] - P[i - 1]).length if i else (P[1] - P[0]).length
        nxt = (P[i + 1] - P[i]).length if i < len(P) - 1 else prev
        t.normalize()
        b.handle_left_type = b.handle_right_type = 'FREE'
        b.co = P[i]
        b.handle_left = P[i] - t * prev / 3
        b.handle_right = P[i] + t * nxt / 3


def boolean(obj, cutter, op='DIFFERENCE', sharp=38):
    """Cut one object with another, then throw the cutter away."""
    m = obj.modifiers.new('cut', 'BOOLEAN')
    m.object, m.operation, m.solver = cutter, op, 'EXACT'
    scene = bpy.context.scene.collection.objects      # must be in the scene to be worked out
    home, obj.parent = obj.parent, None               # cut in the object's own space
    scene.link(obj), scene.link(cutter)
    dg = bpy.context.evaluated_depsgraph_get()
    dg.update()
    new = bpy.data.meshes.new_from_object(obj.evaluated_get(dg), depsgraph=dg)
    obj.modifiers.clear()
    scene.unlink(obj)
    obj.parent = home
    old, name = obj.data, obj.data.name
    obj.data = new
    bpy.data.meshes.remove(old)
    new.name = name
    cm = cutter.data
    bpy.data.objects.remove(cutter)
    bpy.data.meshes.remove(cm)
    if new.has_custom_normals:
        with bpy.context.temp_override(object=obj, active_object=obj, selected_objects=[obj]):
            bpy.ops.mesh.customdata_custom_splitnormals_clear()
    tidy(new, sharp)
    return obj


# ---------------------------------------------------------------- posing
def world(o):
    """World matrix worked out from the parents, always up to date."""
    m = o.matrix_basis.copy()
    while o.parent:
        o = o.parent
        m = o.matrix_basis @ m
    return m


def set_world(o, m):
    """Put an object somewhere in the room, whatever its parent is."""
    o.matrix_basis = (world(o.parent).inverted() @ m) if o.parent else m


def look_matrix(origin, forward, up=(0, 0, 1)):
    """A placement whose front (-Y) points along forward and whose top is up."""
    y = -Vector(forward).normalized()
    x = y.cross(Vector(up)).normalized()
    z = x.cross(y).normalized()
    return Matrix.Translation(origin) @ Matrix((x, y, z)).transposed().to_4x4()


def copy_item(coll, name, into, only=None):
    """Copy an item's objects (sharing the meshes) into another collection."""
    c = bpy.data.collections.new(name)
    into.children.link(c)
    made = {}
    for o in coll.objects:
        n = o.copy()
        if o.type == 'CURVE':
            n.data = o.data.copy()
        n['part'] = o.get('part', o.name)
        made[o] = n
        c.objects.link(n)
    for o, n in made.items():
        if o.parent in made:
            n.parent = made[o.parent]
        for m in n.modifiers:
            if m.type == 'HOOK' and m.object in made:
                m.object = made[m.object]
    c['parts'] = {n['part']: n.name for n in made.values()}
    return c


def part(coll, name):
    """Find a part of a copied (or original) item by its library name."""
    if 'parts' in coll:
        return bpy.data.objects[coll['parts'][name]]
    return coll.objects[name]
