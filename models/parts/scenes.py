"""Puts the items together: the living room (two set-ups) and the line-up."""
import math
import bpy
from mathutils import Matrix, Vector
from . import gear, people, studio
from .core import *   # noqa: F401,F403
from .items import COLLECTION
from .room import ROOM_W, ROOM_D, SEAT, TABLE

WALL_Y = 2.0                       # the picture wall
SIDE_X = ROOM_W / 2                # the side wall
PICTURE = Vector((.32, WALL_Y, .93))   # middle of the picture's bottom edge
LOOK = PICTURE + Vector((0, 0, gear.SCREEN_H / 2))
RUG = .0125                        # height of the rug's top


def turn(forward):
    """Angle about Z that makes an item's front (-Y) face this way."""
    return math.atan2(forward[0], -forward[1])


class Set:
    """One arrangement: a Blender scene with its own copies of the items."""

    def __init__(self, name):
        self.scene = bpy.data.scenes.new(name)
        self.root = bpy.data.collections.new(name + ' items')
        self.scene.collection.children.link(self.root)
        self.lights = bpy.data.collections.new(name + ' lights')
        self.scene.collection.children.link(self.lights)
        self.cams = bpy.data.collections.new(name + ' cameras')
        self.scene.collection.children.link(self.cams)
        self.tag = name

    def put(self, item, at=(0, 0, 0), forward=None, angle=None, name=None):
        src = bpy.data.collections[COLLECTION[item]]
        c = copy_item(src, f'{self.tag}: {name or COLLECTION[item]}', self.root)
        r = [o for o in c.objects if not o.parent][0]
        r.location = at
        r.rotation_euler.z = turn(forward) if forward else math.radians(angle or 0)
        return c

    def camera(self, name, at, to, lens, blur=None, picture=None, hide=()):
        o = studio.camera(self.cams, name, at, to, lens, blur)
        if picture:
            o['picture'] = picture
        if hide:
            o['hide'] = ','.join(f'{self.tag}: {h}' for h in hide)
        return o


def aim_projector(p, table_at, z):
    """Stand the projector on the table and tilt it at the middle of the picture."""
    stand, body = part(p, 'Projector_Stand'), part(p, 'Projector_Body')
    d = LOOK - Vector((table_at[0], table_at[1], z + gear.LENS_HEIGHT))
    stand.location = (table_at[0], table_at[1], z)
    stand.rotation_euler.z = turn(d)
    body.rotation_euler.x = -math.atan2(d.z, math.hypot(d.x, d.y))
    return world(part(p, 'Projector_Lens')).translation


def sit(coll, who, chair_at, forward, seat_z, lean=9, hip_y=-.15, feet=.115):
    """Sit a character in the armchair: hips on the cushion, feet flat on the floor."""
    root = part(coll, who)
    root.location, root.rotation_euler.z = chair_at, turn(forward)
    m = world(root)
    hips = part(coll, f'{who}_Hips')
    hips.location = (0, hip_y, seat_z - chair_at[2] + .050)
    part(coll, f'{who}_Body').rotation_euler.x = math.radians(-lean)
    f = m.to_3x3() @ Vector((0, -1, 0))
    for q, s in ((1, 'L'), (-1, 'R')):
        out = m.to_3x3() @ Vector((q * .12, -1, 0))
        people.step(coll, who, s, m @ Vector((q * feet, hip_y - .300, 0)), out, pole=f + Vector((0, 0, 1)))
    return m


def look_at(coll, who, target, most=60, nod=0):
    """Turn the head towards something, but never further than is comfortable."""
    h = part(coll, f'{who}_Head')
    d = world(h.parent).inverted().to_3x3() @ (Vector(target) - world(h).translation)
    a = max(-most, min(most, math.degrees(math.atan2(d.x, -d.y))))
    h.rotation_mode = 'YXZ'
    h.rotation_euler = (math.radians(nod), 0, math.radians(a))


def shell(s):
    """Walls, floor, window, frames and the picture itself."""
    s.put('floor', (0, WALL_Y - ROOM_D / 2, 0))
    s.put('wall-back', (0, WALL_Y, 0))
    s.put('wall-side', (SIDE_X, WALL_Y - ROOM_D / 2, 0), (-1, 0))
    s.put('window', (SIDE_X, .12, .92), (-1, 0))
    s.put('picture-frames', (-1.42, WALL_Y - .001, 1.46))
    lamp = s.put('lamp', (1.82, 1.58, 0))
    part(lamp, 'Lamp_Shade').visible_shadow = False    # lets the lamp light the corner evenly
    s.put('plant', (-1.72, 1.50, 0), angle=20)
    s.put('screen', PICTURE)


def add_beam(s, lens):
    x = gear.SCREEN_W / 2
    q = [PICTURE + Vector((a, -.006, b)) for a, b in ((-x, 0), (x, 0), (x, gear.SCREEN_H), (-x, gear.SCREEN_H))]
    me = gear.beam_mesh('Beam ' + s.tag, lens, q)
    c = bpy.data.collections.new(f'{s.tag}: LightBeam')
    s.root.children.link(c)
    o = link(bpy.data.objects.new('Beam', me), coll=c)
    o['part'] = 'Beam'
    o.visible_shadow = False


def power_cable(s, p, pts):
    body = world(part(p, 'Projector_Body'))
    plug, back = body @ (gear.SOCKET + Vector((0, .010, -.012))), body @ (gear.SOCKET + Vector((0, .016, -.034)))
    c = bpy.data.collections.new(f'{s.tag}: PowerCable')
    s.root.children.link(c)
    cu = bpy.data.curves.new('PowerCable', 'CURVE')
    cu.dimensions, cu.bevel_depth, cu.bevel_resolution, cu.resolution_u, cu.use_fill_caps = '3D', .0022, 2, 8, True
    cu.materials.append(mat('Power cable', '#3a424a', .6))
    set_cord(cu, [plug, back] + pts)
    o = link(bpy.data.objects.new('PowerCable', cu), coll=c)
    o['part'] = 'PowerCable'
    k = Shape()
    k.add(slab(.0150, .0240, .0170, .0030, .0020, .0004, 3, 2), mat('Power cable', '#3a424a', .6), FRONT.inverted())
    q = link(bpy.data.objects.new('PowerPlug', k.mesh('PowerPlug')), coll=c)
    q['part'] = 'PowerPlug'
    q.matrix_world = body @ Matrix.Translation(gear.SOCKET)
    k = Shape()
    pale = mat('Pale grey plastic', '#d5d9dc', .4)
    k.add(slab(.075, .115, .008, .008, .003, .001, 4, 2), mat('White plastic', '#eceeec', .32), FRONT)
    k.add(slab(.030, .034, .030, .008, .004, .001, 4, 2), pale, T(0, -.007, -.025) @ FRONT)
    w = link(bpy.data.objects.new('WallSocket', k.mesh('WallSocket')), coll=c)
    w['part'] = 'WallSocket'
    w.location, w.rotation_euler.z = (SIDE_X - .001, pts[-1].y, pts[-1].z + .045), math.radians(-90)


def lights(s):
    c = s.lights
    studio.area(c, 'Big soft light', (-2.6, -3.2, 3.6), (.4, .4, .7), 2.8, 140, (1, .975, .94))
    studio.area(c, 'Window daylight', (1.95, .10, 1.55), (-.4, -.3, .5), 1.0, 26, (.90, .96, 1))
    studio.area(c, 'Front fill', (-.6, -4.6, 1.6), (.3, .5, .9), 2.6, 30, (1, .97, .94))
    studio.point(c, 'Lamp glow', (1.82, 1.58, 1.40), 6, (1, .80, .56), .22)
    studio.area(c, 'Picture glow', (PICTURE.x, WALL_Y - .06, LOOK.z), (PICTURE.x, 0, .6), 1.2, 7, (.95, .98, 1))
    studio.world_light(s.scene, (1, .985, .96), .60, backdrop='#e3ede8')


def play_seated(s, chair_at, f):
    """The knitter in the armchair with a Wii Remote and a Nunchuk."""
    k = s.put('knitter')
    m = sit(k, 'Knitter', chair_at, f, chair_at[2] + SEAT)
    side = m.to_3x3() @ Vector((1, 0, 0))
    right = m @ Vector((-.185, -.475, .735))
    left = m @ Vector((.150, -.430, .640))
    people.reach(k, 'Knitter', 'R', right, -side + Vector((0, 0, -.8)))
    people.reach(k, 'Knitter', 'L', left, side + Vector((0, 0, -.8)))
    remote, nun = s.put('wii-remote'), s.put('nunchuk')
    drop_strap(remote)
    aim = (LOOK - right).normalized()
    people.hold(k, 'Knitter', 'R', part(remote, 'WiiRemote'), aim, shift=(0, -.018, -.0146))
    people.hold(k, 'Knitter', 'L', part(nun, 'Nunchuk'), (aim * .8 + side * -.35 + Vector((0, 0, .10))), shift=(0, -.016, -.0138))
    gear.connect_nunchuk(nun, remote, sag=.10, side=-aim * -.05)
    look_at(k, 'Knitter', LOOK, 14, -3)
    return k


def drop_strap(remote):
    for n in ('WiiRemote_Strap', 'WiiRemote_StrapSlider'):
        o = part(remote, n)
        bpy.data.objects.remove(o)
        # the item keeps its strap; this copy simply goes without


def stand_on_board(s, at, f, lean=5, arms=((.36, -.10, .80), (-.36, -.14, .86))):
    """The whittler on the balance board, knees soft, arms out for balance."""
    b = s.put('balance-board', at, f)
    w = s.put('whittler', at, f)
    root = part(w, 'Whittler')
    m = world(root)
    r3 = m.to_3x3()
    hips = part(w, 'Whittler_Hips')
    hips.location = (.012, .035, people.HIP + .0532 - .030)
    part(w, 'Whittler_Body').rotation_euler = (math.radians(7), math.radians(lean), 0)
    for q, side, mark in ((1, 'L', 'BalanceBoard_LeftFoot'), (-1, 'R', 'BalanceBoard_RightFoot')):
        sole = world(part(b, mark)).translation + r3 @ Vector((-q * .004, .035, 0))
        people.step(w, 'Whittler', side, sole, r3 @ Vector((q * .10, -1, 0)), pole=r3 @ Vector((q * .1, -1, 0)))
        tx, ty, tz = arms[0 if q > 0 else 1]
        people.reach(w, 'Whittler', side, m @ Vector((tx * 1.28, ty, tz + .05)), r3 @ Vector((q * .4, .8, -1)))
    look_at(w, 'Whittler', LOOK, 55)
    return w, b


def furnish_table(s, at, z):
    s.put('side-table', (at[0], at[1], z), angle=35)
    p = s.put('projector')
    lens = aim_projector(p, at, z + TABLE)
    add_beam(s, lens)
    return p


def build_room():
    """Main set-up: one playing from the armchair, one on the balance board."""
    s = Set('Room')
    shell(s)
    chair, f = Vector((1.13, -.42, RUG)), Vector((-.72, .69, 0)).normalized()
    s.put('rug', (.78, -.52, 0), angle=-14)
    s.put('armchair', chair, f)
    table = (.30, -.80)
    p = furnish_table(s, table, RUG)
    top = RUG + TABLE + .0006
    s.put('mug', (table[0] + .075, table[1] - .135, top), angle=215)
    s.put('projector-remote', (table[0] - .125, table[1] + .005, top), angle=172)
    power_cable(s, p, [Vector((table[0] + .06, table[1] - .20, top + .010)), Vector((table[0] + .085, table[1] - .262, top - .06)),
                       Vector((table[0] + .10, table[1] - .285, .20)), Vector((table[0] + .20, table[1] - .33, RUG + .0045)),
                       Vector((.98, -1.30, RUG + .0045)), Vector((1.7, -1.22, .008)), Vector((2.08, -1.12, .014)), Vector((2.165, -1.08, .08)), Vector((2.172, -1.08, .25))])
    play_seated(s, chair, f)
    w, _ = stand_on_board(s, Vector((-1.32, .40, 0)), LOOK - Vector((-1.32, .40, LOOK.z)))
    look_at(w, 'Whittler', (1.13, .10, 1.1), 58)          # a glance at the other player
    s.put('second-chair', (1.42, -1.88, 0), (-.62, .78))
    s.put('wool-ball', (-.02, -.02, RUG), angle=10)
    lights(s)
    s.camera('Wide room', (-2.05, -4.75, 2.05), (.26, .36, .83), 30.5, picture='home')
    s.camera('Seated player', (-2.10, -1.30, 1.25), (.58, .47, .92), 28, picture='goose',
             hide=('Whittler', 'BalanceBoard', 'SecondChair', 'WoolBall'))
    s.camera('Projector close-up', (-.17, -.26, .74), (.285, -.80, .600), 46, 5.6, picture='home', hide=('Whittler', 'BalanceBoard'))
    s.camera('Remote in hand', (-.10, .10, 1.06), (.92, -.26, .87), 40, 8, picture='goose', hide=('Whittler', 'BalanceBoard', 'LightBeam'))
    moving_camera(s)
    s.scene.camera = s.cams.objects['Wide room']
    return s


def build_board_room():
    """Second set-up: the balance board in front of a game."""
    s = Set('Balance board')
    shell(s)
    at = Vector((1.12, .16, 0))
    f = (LOOK - at) * Vector((1, 1, 0))
    w, _ = stand_on_board(s, at, f, lean=-6)
    look_at(w, 'Whittler', (-1.0, 1.9, 1.3), 40)
    table = (.05, -1.10)
    furnish_table(s, table, 0)
    s.put('second-chair', (1.55, -1.25, 0), (-.80, .60))
    lights(s)
    s.camera('On the board', (-2.10, -1.30, 1.20), (.60, .52, .84), 28, picture='ducks', hide=('LightBeam',))
    s.camera('Feet on the board', (.02, -.42, .52), (.96, .24, .16), 45, 5.6, picture='ducks')
    s.scene.camera = s.cams.objects['On the board']
    return s


def moving_camera(s):
    """A slow seven-second drift from the doorway towards the picture."""
    aim = bpy.data.objects.new('Moving camera looks here', None)
    aim.empty_display_size = .1
    s.cams.objects.link(aim)
    cam = s.camera('Moving camera', (0, 0, 0), (0, 1, 0), 32, picture='home')
    cam.rotation_euler = (0, 0, 0)
    c = cam.constraints.new('TRACK_TO')
    c.target, c.track_axis, c.up_axis = aim, 'TRACK_NEGATIVE_Z', 'UP_Y'
    s.scene.render.fps = 24
    s.scene.frame_start, s.scene.frame_end = 1, 168
    a0, a1 = Vector((-2.45, -4.75, 2.20)), Vector((-1.55, -2.95, 1.50))
    b0, b1 = Vector((.05, .40, .82)), Vector((.36, .55, .98))
    for i in range(0, 169, 12):
        t = i / 168
        e = t * t * (3 - 2 * t)
        fr = max(1, i)
        swing = Vector((-.10, .16, 0)) * math.sin(math.pi * e)
        cam.location = a0.lerp(a1, e) + swing
        cam.keyframe_insert('location', frame=fr)
        aim.location = b0.lerp(b1, e)
        aim.keyframe_insert('location', frame=fr)


def build_lineup():
    """Every piece of equipment side by side at its true relative size."""
    s = Set('Equipment line-up')
    c = bpy.data.collections.new('Equipment line-up: Backdrop')
    s.root.children.link(c)
    prof = [(-3.0, 0), (.55, 0)] + [(.55 + .5 * math.sin(a), .5 - .5 * math.cos(a)) for a in (i / 12 * TAU / 4 for i in range(1, 13))] + [(1.05, 3)]
    v = [(x, y, z) for y, z in prof for x in (-4, 4)]
    me = bpy.data.meshes.new('Backdrop')
    me.from_pydata(v, [], [(2 * i, 2 * i + 1, 2 * i + 3, 2 * i + 2) for i in range(len(prof) - 1)])
    me.materials.append(mat('Backdrop', '#d3e5de', .9))
    me.shade_smooth()
    link(bpy.data.objects.new('Backdrop', me), coll=c)['part'] = 'Backdrop'
    s.put('balance-board', (.02, .155, 0))
    p = s.put('projector', (-.42, .06, 0), angle=-24)
    part(p, 'Projector_Body').rotation_euler.x = math.radians(-8)
    s.put('projector-remote', (-.315, -.135, 0), angle=-14)
    s.put('wii-remote', (-.165, -.150, 0), angle=-10)
    s.put('nunchuk', (.005, -.150, 0), angle=-6)
    s.put('phone', (.270, -.135, .0008), angle=8)
    s.put('tablet', (.455, -.035, .0008), angle=10)
    studio.area(s.lights, 'Key', (-1.4, -1.5, 2.0), (0, 0, 0), 1.3, 46, (1, .97, .93))
    studio.area(s.lights, 'Fill', (1.9, -1.2, 1.3), (0, 0, 0), 1.6, 9, (.94, .97, 1))
    studio.area(s.lights, 'Back', (.4, 1.0, 1.7), (0, 0, 0), 1.0, 9)
    studio.world_light(s.scene, (1, 1, 1), .40, 'Line-up light')
    s.camera('Line-up', (.02, -1.50, .98), (.062, -.005, .035), 52)
    s.scene.camera = s.cams.objects['Line-up']
    return s
