"""Example: change a pose and render it. Run from the repository's top folder:

  blender -b models/library.blend -P models/example_pose.py -- wave.jpg

The knitter lets go of the Nunchuk and waves. Copy this file and change the numbers.
"""
import sys
from pathlib import Path
import bpy

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
sys.dont_write_bytecode = True
from parts import people, studio          # noqa: E402
from parts.core import part, world        # noqa: E402

scene = bpy.data.scenes['Room']
who = bpy.data.collections['Room: Knitter']           # the copy sitting in the room
bpy.data.collections['Room: Nunchuk'].hide_render = True

# Points are in metres in the character's own space: +X its left, -Y its front, Z up.
here = world(part(who, 'Knitter'))
people.set_hand(who, 'Knitter', 'L', 'open')
people.reach(who, 'Knitter', 'L', here @ people.Vector((.42, -.22, 1.02)),
             pole=here.to_3x3() @ people.Vector((1, 0, -.6)))
part(who, 'Knitter_Hand_L').rotation_euler = (0, 0, 0)     # straight on from the arm
part(who, 'Knitter_Head').rotation_euler.z = .5             # turn the head to its left (radians)

studio.use_gpu()
studio.settings(scene, 1280, 720, 64)
scene.camera = bpy.data.objects['Seated player']
for name in scene.camera['hide'].split(','):            # this view leaves some things out
    bpy.data.collections[name].hide_render = True
scene.render.filepath = str(Path(sys.argv[-1]).resolve())
bpy.ops.render.render(write_still=True, scene=scene.name)
