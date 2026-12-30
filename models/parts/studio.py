"""Cameras, lights and render settings."""
import math
import bpy
from mathutils import Vector
from .core import lin


def use_gpu():
    p = bpy.context.preferences.addons['cycles'].preferences
    try:
        p.compute_device_type = 'METAL'
        p.get_devices()
        for d in p.devices:
            d.use = d.type == 'METAL'
        return any(d.use for d in p.devices)
    except Exception:
        return False


def settings(sc, w=1920, h=1080, samples=128, clear=False):
    r = sc.render
    r.engine = 'CYCLES'
    r.resolution_x, r.resolution_y, r.resolution_percentage = w, h, 100
    sc.cycles.device = 'GPU'
    sc.cycles.samples = samples
    sc.cycles.use_denoising = True
    sc.cycles.use_adaptive_sampling = True
    sc.cycles.max_bounces = 8
    sc.cycles.transparent_max_bounces = 12
    sc.cycles.sample_clamp_indirect = 6
    sc.cycles.seed = 1
    r.film_transparent = clear
    for k in ('filename', 'date', 'time', 'frame', 'camera', 'scene', 'render_time', 'memory', 'hostname'):
        setattr(r, 'use_stamp_' + k, False)            # no computer details inside the pictures
    sc.view_settings.view_transform = 'Khronos PBR Neutral'
    sc.view_settings.exposure = 0
    if clear:
        r.image_settings.file_format = 'PNG'
        r.image_settings.color_mode = 'RGBA'
    else:
        r.image_settings.file_format = 'JPEG'
        r.image_settings.quality = 88


def world_light(sc, color=(1, .98, .95), strength=.5, name='Soft room light', backdrop=None):
    w = bpy.data.worlds.get(name) or bpy.data.worlds.new(name)
    w.use_nodes = True
    bg = w.node_tree.nodes.get('Background')
    bg.inputs[0].default_value = (*color, 1)
    bg.inputs[1].default_value = strength
    if backdrop:                       # what the camera sees beyond the cut-away room
        nt = w.node_tree
        path, mix, plain = (nt.nodes.new(f'ShaderNode{t}') for t in ('LightPath', 'MixShader', 'Background'))
        plain.inputs[0].default_value = lin(backdrop)
        nt.links.new(path.outputs['Is Camera Ray'], mix.inputs[0])
        nt.links.new(bg.outputs[0], mix.inputs[1])
        nt.links.new(plain.outputs[0], mix.inputs[2])
        nt.links.new(mix.outputs[0], nt.nodes['World Output'].inputs[0])
    sc.world = w


def area(coll, name, at, to, size, watts, color=(1, 1, 1)):
    d = bpy.data.lights.new(name, 'AREA')
    d.shape, d.size, d.energy, d.color = 'DISK', size, watts, color
    o = bpy.data.objects.new(name, d)
    coll.objects.link(o)
    o.location = at
    o.rotation_euler = (Vector(to) - Vector(at)).to_track_quat('-Z', 'Y').to_euler()
    return o


def point(coll, name, at, watts, color=(1, .82, .6), size=.08):
    d = bpy.data.lights.new(name, 'POINT')
    d.energy, d.color, d.shadow_soft_size = watts, color, size
    o = bpy.data.objects.new(name, d)
    coll.objects.link(o)
    o.location = at
    return o


def camera(coll, name, at, to, lens=35, blur=None):
    """blur: f-stop. Focus falls on the point looked at."""
    d = bpy.data.cameras.new(name)
    d.lens, d.clip_start, d.clip_end = lens, .01, 100
    o = bpy.data.objects.new(name, d)
    coll.objects.link(o)
    o.location = at
    o.rotation_euler = (Vector(to) - Vector(at)).to_track_quat('-Z', 'Y').to_euler()
    if blur:
        d.dof.use_dof, d.dof.aperture_fstop = True, blur
        d.dof.focus_distance = (Vector(to) - Vector(at)).length
    return o


def bounds(objs):
    """Real-world box round some objects, from their finished shapes."""
    dg = bpy.context.evaluated_depsgraph_get()
    dg.update()
    lo, hi = Vector((1e9,) * 3), Vector((-1e9,) * 3)
    for o in objs:
        if o.type not in {'MESH', 'CURVE'}:
            continue
        e = o.evaluated_get(dg)
        me = e.to_mesh()
        m = e.matrix_world
        for v in me.vertices:
            p = m @ v.co
            for i in range(3):
                lo[i], hi[i] = min(lo[i], p[i]), max(hi[i], p[i])
        e.to_mesh_clear()
    return lo, hi


def item_studio(sc, objs, view=(-30, 20), lens=70, margin=1.10):
    """Frame some objects with a camera and three soft lights scaled to fit."""
    lo, hi = bounds(objs)
    mid, r = (lo + hi) / 2, (hi - lo).length / 2
    az, el = (math.radians(a) for a in view)
    d = Vector((math.sin(az) * math.cos(el), -math.cos(az) * math.cos(el), math.sin(el)))
    c = sc.collection
    cam = camera(c, 'Item camera', mid + d * r * 8, mid, lens)
    cam.data.type = 'ORTHO'
    q = cam.rotation_euler.to_matrix().inverted()
    pts = [q @ (Vector((x, y, z)) - mid) for x in (lo.x, hi.x) for y in (lo.y, hi.y) for z in (lo.z, hi.z)]
    cam.data.ortho_scale = 2 * margin * max(max(abs(p.x), abs(p.y)) for p in pts)
    cam.data.clip_end = r * 40
    sc.camera = cam
    k = r * r
    area(c, 'Key', mid + Vector((-1.6, -2.2, 2.6)) * r, mid, 2.2 * r, 95 * k, (1, .97, .92))
    area(c, 'Fill', mid + Vector((2.8, -1.6, 1.0)) * r, mid, 3 * r, 30 * k, (.93, .97, 1))
    area(c, 'Rim', mid + Vector((1.0, 2.6, 2.4)) * r, mid, 2 * r, 60 * k)
    world_light(sc, (1, 1, 1), .42, 'Item light')
