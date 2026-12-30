"""The projector on its own, turning once all the way round.

  blender -b models/library.blend -P models/turntable.py -- --out /tmp/turn            (all frames, into a folder)
  blender -b models/library.blend -P models/turntable.py -- --out /tmp/turn --frames 0,60,120
  ffmpeg -framerate 30 -i /tmp/turn/f%04d.jpg -c:v libx264 -crf 16 -pix_fmt yuv420p -movflags +faststart turn.mp4
"""
import argparse, math, sys
from pathlib import Path
import bpy
from mathutils import Vector
sys.path.insert(0, str(Path(__file__).resolve().parent))
from parts import studio

ap = argparse.ArgumentParser()
ap.add_argument('--out', default='turn')
ap.add_argument('--size', default='1280x720')
ap.add_argument('--samples', type=int, default=24)
ap.add_argument('--total', type=int, default=240, help='frames in one full turn')
ap.add_argument('--frames', help='only these, separated by commas, or first-last')
a = ap.parse_args(sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else [])

sc = bpy.data.scenes['Equipment line-up']
bpy.context.window.scene = sc
for c in sc.collection.children_recursive:
    if c.name.startswith('Equipment line-up: ') and not c.name.endswith((': Projector', ': Backdrop')):
        c.hide_render = True
p = sc.objects['Projector_Stand.003']
p.location = (0, .05, 0)
start = p.rotation_euler.z + math.radians(40)
cam = sc.objects['Line-up']
cam.location = (0, -1.05, .42)
cam.data.lens = 116
cam.rotation_euler = (Vector((0, .05, .055)) - cam.location).to_track_quat('-Z', 'Y').to_euler()
sc.camera = cam
studio.use_gpu()
w, h = map(int, a.size.split('x'))
studio.settings(sc, w, h, a.samples)
sc.render.use_persistent_data = False      # keeping it on turned some parts solid black (Blender 5.2, Mac GPU)
sc.render.image_settings.quality = 95
Path(a.out).mkdir(parents=True, exist_ok=True)
if a.frames and '-' in a.frames:
    first, last = map(int, a.frames.split('-'))
    todo = range(first, last + 1)
else:
    todo = [int(n) for n in a.frames.split(',')] if a.frames else range(a.total)
for n in todo:
    p.rotation_euler.z = start + 2 * math.pi * n / a.total
    sc.render.filepath = f'{Path(a.out).resolve()}/f{n:04d}.jpg'
    bpy.ops.render.render(write_still=True, scene=sc.name)
