"""Opens every .glb in a clean Blender and checks it against catalogue.json.
Started by build.py, or: blender -b --factory-startup -P models/check.py"""
import json
import sys
from pathlib import Path
import bpy

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
sys.dont_write_bytecode = True
from parts import studio      # noqa: E402

bad = 0
cat = json.loads((HERE / 'catalogue.json').read_text())
for row in cat['items']:
    bpy.ops.wm.read_factory_settings(use_empty=True)
    said = []
    bpy.ops.import_scene.gltf(filepath=str(HERE / row['files']['glb']))
    objs = [o for o in bpy.context.scene.objects]
    base = [o for o in objs if 'size_note' not in row or o.name in row['size_note']]
    if 'size_note' in row:
        names = row['size_note'].replace('Size is for ', '').split(' only')[0].split(' + ')
        base = [o for o in objs if o.name in names]
    lo, hi = studio.bounds(base)
    got = [(b - a) * 1000 for a, b in zip(lo, hi)]
    want = [row['size_mm'][k] for k in ('width', 'depth', 'height')]
    if max(abs(a - b) for a, b in zip(got, want)) > max(.6, max(want) * .002):
        said.append(f'size {[round(g, 1) for g in got]} is not {want}')
    t = row.get('published_or_target_size_mm')
    if t:
        off = max(abs(a - b) for a, b in zip(got, t.values()))
        if off > max(1.6, max(t.values()) * .01):
            said.append(f'{off:.1f} mm away from the published size')
    for m in bpy.data.materials:
        for n in (m.node_tree.nodes if m.node_tree else ()):
            if n.type == 'TEX_IMAGE' and (n.image is None or n.image.size[0] == 0):
                said.append('missing picture in ' + m.name)
    for o in objs:
        if o.type == 'MESH' and not all(o.data.materials):
            said.append('no material on ' + o.name)
    if row['id'] in ('room', 'screen') and 'Screen' not in bpy.data.objects:
        said.append('no object called Screen')
    kb = (HERE / row['files']['glb']).stat().st_size / 1024
    pics = len([i for i in bpy.data.images if i.size[0]])
    print(f"CHECK {row['id']:<17} {'ok ' if not said else 'BAD'} {got[0]:7.1f} x {got[1]:7.1f} x {got[2]:7.1f} mm  "
          f"{row['triangles']:>7} triangles {pics} pictures {kb:6.0f} KB  {'; '.join(said)}")
    bad += bool(said)
print('CHECK finished:', 'all good' if not bad else f'{bad} to look at')
