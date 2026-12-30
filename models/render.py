"""Renders a view from library.blend. Examples, from the repository's top folder:

  blender -b models/library.blend -P models/render.py -- --camera "Wide room" --out /tmp/wide.jpg
  blender -b models/library.blend -P models/render.py -- --camera "Wide room" --picture my-screen.png --out /tmp/new.jpg
  blender -b models/library.blend -P models/render.py -- --list
"""
import argparse
import sys
from pathlib import Path
import bpy

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
sys.dont_write_bytecode = True
from parts import pictures, studio      # noqa: E402

ap = argparse.ArgumentParser()
ap.add_argument('--camera', default='Wide room')
ap.add_argument('--picture', help='home, goose, ducks, dance, owls, kites, or a picture file')
ap.add_argument('--out', default='view.jpg')
ap.add_argument('--size', default='1920x1080')
ap.add_argument('--samples', type=int, default=160)
ap.add_argument('--frames', help='for the moving camera: first-last; --out is then a folder')
ap.add_argument('--list', action='store_true')
a = ap.parse_args(sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else [])

if a.list:
    for sc in bpy.data.scenes:
        for o in sc.objects:
            if o.type == 'CAMERA':
                print(f'{o.name}   (scene: {sc.name})')
    sys.exit()

cam = bpy.data.objects[a.camera]
sc = next(s for s in bpy.data.scenes if cam.name in s.objects)
bpy.context.window.scene = sc
sc.camera = cam
pic = a.picture or cam.get('picture')
if pic:
    path = pictures.screen(pic) if pic in pictures.SCREENS else Path(pic).resolve()
    node = bpy.data.materials['Screen picture'].node_tree.nodes['Picture']
    node.image = bpy.data.images.load(str(path))
for name in filter(None, cam.get('hide', '').split(',')):
    bpy.data.collections[name].hide_render = True
studio.use_gpu()
w, h = map(int, a.size.split('x'))
studio.settings(sc, w, h, a.samples)
if a.frames:
    Path(a.out).mkdir(parents=True, exist_ok=True)
    first, last = map(int, a.frames.split('-'))
    sc.frame_start, sc.frame_end = first, last
    sc.render.use_persistent_data = False      # keeping it on can turn parts solid black (Blender 5.2, Mac GPU)
    sc.render.image_settings.quality = 95
    sc.render.filepath = str(Path(a.out).resolve()) + '/f'
    bpy.ops.render.render(animation=True, scene=sc.name)
else:
    sc.render.filepath = str(Path(a.out).resolve())
    bpy.ops.render.render(write_still=True, scene=sc.name)
