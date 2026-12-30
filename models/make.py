"""Runs inside Blender: builds every item and scene, writes library.blend,
the .glb files, the item pictures and catalogue.json. Started by build.py."""
import json
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path
import bpy

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
sys.dont_write_bytecode = True
from parts import items, pictures, scenes, studio      # noqa: E402
from parts.core import part                            # noqa: E402

ARGS = sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else []
FAST = 'fast' in ARGS          # skip the pictures of single items


def triangles(objs):
    dg = bpy.context.evaluated_depsgraph_get()
    dg.update()
    n = 0
    for o in objs:
        if o.type in {'MESH', 'CURVE'}:
            e = o.evaluated_get(dg)
            me = e.to_mesh()
            me.calc_loop_triangles()
            n += len(me.loop_triangles)
            e.to_mesh_clear()
    return n


def export(scene, path):
    with bpy.context.temp_override(scene=scene, view_layer=scene.view_layers[0]):
        bpy.context.window.scene = scene
        bpy.ops.export_scene.gltf(
            filepath=str(path), export_format='GLB', use_active_scene=True, export_yup=True,
            export_animations=False, export_cameras=False, export_lights=False, export_extras=False,
            export_apply=False, export_image_format='AUTO', export_skins=False, export_morph=False)


def main():
    bpy.ops.wm.read_factory_settings(use_empty=True)
    studio.use_gpu()
    lib = bpy.context.scene
    lib.name = 'Library'
    pictures.TMP.mkdir(exist_ok=True)
    (HERE / 'glb').mkdir(exist_ok=True)
    (HERE / 'renders/items').mkdir(parents=True, exist_ok=True)
    rows = []

    for key, it in items.ITEMS.items():
        c = it['make']()
        items.COLLECTION[key] = c.name
        tmp = bpy.data.scenes.new('_one')
        tmp.collection.children.link(c)
        bpy.context.window.scene = tmp
        meas = [o for o in c.objects if not it.get('measure') or o.name in it['measure']]
        lo, hi = studio.bounds(meas)
        size = [round((b - a) * 1000, 1) for a, b in zip(lo, hi)]
        a, b = studio.bounds(c.objects)
        whole = [round((q - p) * 1000, 1) for p, q in zip(a, b)]
        n = triangles(c.objects)
        export(tmp, HERE / f'glb/{key}.glb')
        if not FAST:
            studio.item_studio(tmp, c.objects, it['view'])
            studio.settings(tmp, 800, 800, 64, True)
            tmp.render.filepath = str(HERE / f'renders/items/{key}.png')
            bpy.ops.render.render(write_still=True, scene=tmp.name)
        row = dict(
            id=key, name=it['title'],
            files=dict(glb=f'glb/{key}.glb', blend=f'library.blend (collection "{c.name}")', picture=f'renders/items/{key}.png'),
            size_mm=dict(width=size[0], depth=size[1], height=size[2]), size_source=it['source'],
            use=it['use'], posable_parts=it['parts'], triangles=n, licence='Our own model. No copied meshes, textures or logos.')
        if it['size']:
            row['published_or_target_size_mm'] = dict(zip(('width', 'depth', 'height'), it['size']))
        if it.get('measure'):
            row['size_note'] = 'Size is for ' + ' + '.join(it['measure']) + ' only, without cable or strap.'
            row['whole_file_size_mm'] = dict(zip(('width', 'depth', 'height'), whole))
        rows.append(row)
        bpy.context.window.scene = lib
        for o in list(tmp.collection.objects):
            d = o.data
            bpy.data.objects.remove(o)
            (bpy.data.cameras if isinstance(d, bpy.types.Camera) else bpy.data.lights).remove(d)
        bpy.data.scenes.remove(tmp)
        lib.collection.children.link(c)
        c.asset_mark()
        c.asset_data.description = f"{it['title']}. {it['use']}"
        c.asset_data.author = 'GranDroid'
        c.asset_data.license = 'Our own model'
        for t in ('equipment' if key in ('projector', 'projector-remote', 'wii-remote', 'nunchuk', 'balance-board', 'tablet', 'phone') else
                  'character' if key in ('knitter', 'whittler') else 'room',):
            c.asset_data.tags.new(t)
        pic = HERE / f'renders/items/{key}.png'
        if pic.exists():
            small = pictures.TMP / f'preview-{key}.png'
            subprocess.run(['magick', str(pic), '-resize', '256x256', str(small)], check=True)
            with bpy.context.temp_override(id=c):
                bpy.ops.ed.lib_id_load_custom_preview(filepath=str(small))

    room = scenes.build_room()
    board = scenes.build_board_room()
    line = scenes.build_lineup()
    for s in (room, board, line):
        studio.settings(s.scene)

    # room.glb: the main set-up with clean names, so the wall picture is called "Screen"
    keep = {o: o.name for o in bpy.data.objects}
    for o in keep:
        o.name = '~' + o.name[:50]
    for o in room.scene.objects:
        if o.get('part'):
            o.name = o['part']
    room.scene.collection.children.unlink(room.cams)          # models only
    export(room.scene, HERE / 'glb/room.glb')
    room.scene.collection.children.link(room.cams)
    for o in keep:
        o.name = '~' + o.name[:50]
    for o, n in keep.items():
        o.name = n
    bpy.context.view_layer.update()
    n = triangles([o for o in room.scene.objects])
    lo, hi = studio.bounds(room.scene.objects)
    rows.append(dict(
        id='room', name='Whole living room', files=dict(glb='glb/room.glb', blend='library.blend (scene "Room")', picture='renders/wide-room.jpg'),
        size_mm=dict(zip(('width', 'depth', 'height'), [round((b - a) * 1000, 1) for a, b in zip(lo, hi)])), size_source='chosen by us',
        use='The whole scene for web pages. The wall picture is the mesh called "Screen"; the see-through light is "Beam".',
        posable_parts={'Screen': 'swap its picture', 'Beam': 'hide it if you like', 'Knitter_...': 'as in the knitter item', 'Whittler_...': 'as in the whittler item'},
        triangles=n, licence='Our own model. The wall picture is our own home screen.'))

    # lay the library out in rows so that opening the file is not a pile
    x = y = tall = 0
    for key in items.ITEMS:
        c = bpy.data.collections[items.COLLECTION[key]]
        bpy.context.window.scene = lib
        lo, hi = studio.bounds(c.objects)
        w, d = hi.x - lo.x, hi.y - lo.y
        gap = .25
        if x + w > 14:
            x, y, tall = 0, y - tall - .6, 0
        root = [o for o in c.objects if not o.parent][0]
        root.location.x += x - lo.x
        root.location.y += y - hi.y
        c.instance_offset = root.location
        x, tall = x + w + gap, max(tall, d)

    for row in rows:
        f = HERE / row['files']['glb']
        row['glb_kilobytes'] = round(f.stat().st_size / 1024)
    (HERE / 'catalogue.json').write_text(json.dumps(dict(
        about='Our own 3D models of the equipment and a living room. Sizes are measured from the models, in millimetres: width is left to right, depth is front to back.',
        disclaimer='These are our own drawings of real products, without logos. The makers are not connected to this project.',
        items=rows), indent=1, ensure_ascii=False) + '\n')

    bpy.context.window.scene = room.scene
    bpy.ops.file.pack_all()
    for im in bpy.data.images:
        if im.source == 'FILE':
            im.filepath = '//' + Path(im.filepath).name        # no computer paths in the file
            for p in im.packed_files:
                p.filepath = im.filepath
    for screen in bpy.data.screens:                    # forget the last folder shown in file windows
        for sp in (sp for ar in screen.areas for sp in ar.spaces if sp.type == 'FILE_BROWSER' and sp.params):
            sp.params.directory = b'/' + b'_' * 200
            sp.params.directory = b'/'
    # Blender writes the save path into the file, so save somewhere neutral, then move it here
    with tempfile.TemporaryDirectory(dir='/tmp') as d:
        bpy.context.preferences.filepaths.save_version = 0
        bpy.ops.wm.save_as_mainfile(filepath=d + '/library.blend', compress=True, relative_remap=False)
        shutil.move(d + '/library.blend', HERE / 'library.blend')
    print('BUILT', len(rows), 'items')


main()
