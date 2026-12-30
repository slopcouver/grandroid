# GranDroid 3D models

True-to-size models of the equipment, a living room and two robot characters, for pictures, films and web pages.

These are our own drawings of real products. We made them from their general look, with no logos and no copied meshes or textures. The makers aren't connected to this project. The wall picture is our own home screen, and that screen does show the YouTube button.

## What's here
- `library.blend`: everything, for Blender 5.2 or later. The scene "Library" has every item; each one is also in Blender's Asset Browser. "Room", "Balance board" and "Equipment line-up" are ready-made scenes with cameras.
- `glb/`: one file per item for web pages, plus `room.glb` with the whole room.
- `renders/`: finished pictures and a 7-second film. `renders/items/` has each item on a see-through background.
- `catalogue.json`: the list of items, with sizes, where each size came from, and which parts move.
- `parts/`: the code that draws each item. Look for `make_projector()`, `make_armchair()` and so on.

## Rebuild
You need Blender, Python, ImageMagick and ffmpeg. Run these from the repository's top folder.

    python3 models/build.py            # everything
    python3 models/build.py --models   # models, item pictures, catalogue and checks
    python3 models/build.py --views    # the big pictures
    python3 models/build.py --film     # the film
    python3 models/build.py --check    # open every .glb and check it

A rebuild replaces `library.blend`. Save your own changes under another name, or put them in the code.

## Swap the wall picture
Use a 16:9 picture. The built-in names are `home`, `goose`, `ducks`, `dance`, `owls` and `kites`.

    blender -b models/library.blend -P models/render.py -- --camera "Wide room" --picture kites --out kites.jpg
    blender -b models/library.blend -P models/render.py -- --camera "Wide room" --picture my-screen.png --out new.jpg

In Blender: choose the material "Screen picture" and load a new image in the node called "Picture". The tablet and phone work the same way ("Tablet screen", "Phone screen").

On a web page with three.js, `texture` being your new picture:

    texture.colorSpace = THREE.SRGBColorSpace; texture.flipY = false;
    const m = gltf.scene.getObjectByName('Screen').material;
    m.emissiveMap = texture; m.needsUpdate = true;

## Render a view

    blender -b models/library.blend -P models/render.py -- --list
    blender -b models/library.blend -P models/render.py -- --camera "Seated player" --size 1280x720 --samples 64 --out seated.jpg
    blender -b models/library.blend -P models/turntable.py -- --out /tmp/turn     # the projector turning once, as pictures; about 10 minutes

For a new view, open `library.blend`, copy a camera, move it, give it a name, save the file under a new name, and use that name after `--camera`.

## Pose a character
In Blender, pick a part and rotate it (R). Shoulders, elbows, wrists, hips, knees, ankles and the neck all turn at the joint, and what's held in a hand moves with it.

With code, say where a hand or foot should go and the arm or leg bends to reach it. `example_pose.py` is a short example to copy:

    blender -b models/library.blend -P models/example_pose.py -- wave.jpg

- `reach()` puts a hand at a point, and `step()` puts a foot flat on one.
- `set_hand()` switches between an open hand and a grip.
- `hold()` puts a Wii Remote or Nunchuk in a hand.
- `connect_nunchuk()` plugs the Nunchuk into the Remote and hangs the cable.

To aim the projector, turn `Projector_Body`. The light beam is a separate mesh made for one position, so rebuild or hide it if you move the projector.

## Good to know
- Units are metres. Z is up, and things face the front view.
- Sizes marked "estimated" in the catalogue are our guess. Measure the real thing before you rely on one.
- A `build/` folder may appear while pictures are being made. It's scratch space: git ignores it, and you can delete it.
- `room.glb` has no lights in it, so add your own on the web page.
